package com.example.ui.widgets

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalAutoDeckTheme
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Real-time customizable OEM analog clock face drawn via [Canvas].
 * Always driven strictly by the device's system clock ([System.currentTimeMillis]).
 */
@Composable
fun AnalogClockWidgetFace(
    modifier: Modifier = Modifier,
    showDigitalReadout: Boolean = true,
    styleConfig: AnalogClockStyleConfig = AnalogClockStyleConfig(),
    heroLayout: Boolean = false
) {
    val appPalette = LocalAutoDeckTheme.current
    val cfg = remember(styleConfig) { styleConfig.sanitized() }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            val msToNextSecond = 1000L - (nowMs % 1000L)
            delay(msToNextSecond.coerceIn(100L, 1000L))
        }
    }

    val calendar = remember(nowMs) {
        Calendar.getInstance().apply { timeInMillis = nowMs }
    }
    val seconds = calendar.get(Calendar.SECOND)
    val minutes = calendar.get(Calendar.MINUTE) + seconds / 60f
    val hours = (calendar.get(Calendar.HOUR) % 12) + minutes / 60f

    val digitalPattern = if (cfg.use24HourFormat) "HH:mm" else "hh:mm"
    val digitalReadout = remember(nowMs / 60_000L, digitalPattern) {
        SimpleDateFormat(digitalPattern, Locale.getDefault()).format(Date(nowMs))
    }
    val periodReadout = remember(nowMs / 60_000L) {
        SimpleDateFormat("a", Locale.getDefault()).format(Date(nowMs))
    }
    val dateReadout = remember(nowMs / 60_000L) {
        SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date(nowMs))
    }

    val isDarkFace = when (cfg.appearanceMode) {
        ClockAppearanceMode.DARK -> true
        ClockAppearanceMode.LIGHT -> false
        ClockAppearanceMode.FOLLOW_APP -> when (cfg.backgroundColorChoice) {
            ClockColorChoice.WARM_BEIGE -> false
            ClockColorChoice.PURE_BLACK,
            ClockColorChoice.OBSIDIAN,
            ClockColorChoice.DEEP_VIOLET,
            ClockColorChoice.SLATE_BLUE -> true
            ClockColorChoice.THEME_DEFAULT -> !appPalette.isLightTheme
        }
    }

    val dialBaseColor = cfg.backgroundColorChoice.toColorOrNull() ?: if (isDarkFace) {
        appPalette.panelElevated.copy(alpha = 0.92f)
    } else {
        Color(0xFFF6F0E4)
    }
    val dialAccent = cfg.accentColorChoice.toColorOrNull() ?: appPalette.accent
    val primaryInk = if (isDarkFace) Color(0xFFF4F6FB) else Color(0xFF1F1B16)
    val secondaryInk = if (isDarkFace) Color(0xFFB5BED0) else Color(0xFF5D5346)
    val rimColor = if (isDarkFace) dialAccent.copy(alpha = 0.55f) else dialAccent.copy(alpha = 0.65f)
    val sizeScale = cfg.clockSizePercent / 100f

    if (heroLayout) {
        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .testTag("analog_clock_widget_face"),
            contentAlignment = Alignment.Center
        ) {
            val availableHeight = maxHeight
            val readoutReserve = if (showDigitalReadout && availableHeight >= 150.dp) 54.dp else 12.dp
            val maxAllowedDial = minOf(maxWidth, availableHeight - 8.dp).coerceAtLeast(36.dp)
            val baseDial = minOf(maxWidth * 0.84f, (availableHeight - readoutReserve).coerceAtLeast(36.dp))
                .coerceIn(36.dp, minOf(260.dp, maxAllowedDial))
            val dialSize = (baseDial * sizeScale).coerceIn(minOf(80.dp, maxAllowedDial), maxAllowedDial)

            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                AnalogClockDialCanvas(
                    dialSize = dialSize,
                    hours = hours,
                    minutes = minutes,
                    seconds = seconds,
                    cfg = cfg,
                    dialBaseColor = dialBaseColor,
                    primaryInk = primaryInk,
                    secondaryInk = secondaryInk,
                    accentColor = dialAccent,
                    rimColor = rimColor,
                    isDarkFace = isDarkFace
                )
                if (showDigitalReadout && availableHeight >= 130.dp) {
                    Row(
                        modifier = Modifier.padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = digitalReadout,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = appPalette.textPrimary,
                            maxLines = 1,
                            modifier = Modifier.testTag("analog_clock_digital_readout")
                        )
                        if (!cfg.use24HourFormat) {
                            Text(
                                text = periodReadout,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = dialAccent,
                                maxLines = 1,
                                modifier = Modifier.padding(bottom = 2.dp)
                            )
                        }
                        Text(
                            text = "• $dateReadout",
                            style = MaterialTheme.typography.bodySmall,
                            color = appPalette.textSecondary,
                            maxLines = 1,
                            modifier = Modifier
                                .padding(bottom = 2.dp)
                                .testTag("analog_clock_date_readout")
                        )
                    }
                }
            }
        }
    } else {
        Row(
            modifier = modifier
                .fillMaxSize()
                .testTag("analog_clock_widget_face"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                AnalogClockDialCanvas(
                    dialSize = (84.dp * sizeScale).coerceIn(66.dp, 102.dp),
                    hours = hours,
                    minutes = minutes,
                    seconds = seconds,
                    cfg = cfg,
                    dialBaseColor = dialBaseColor,
                    primaryInk = primaryInk,
                    secondaryInk = secondaryInk,
                    accentColor = dialAccent,
                    rimColor = rimColor,
                    isDarkFace = isDarkFace
                )
            }

            if (showDigitalReadout) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = digitalReadout,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = appPalette.textPrimary,
                        maxLines = 1,
                        modifier = Modifier.testTag("analog_clock_digital_readout")
                    )
                    Text(
                        text = if (cfg.use24HourFormat) "24H • $dateReadout" else periodReadout,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = dialAccent,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun AnalogClockDialCanvas(
    dialSize: Dp,
    hours: Float,
    minutes: Float,
    seconds: Int,
    cfg: AnalogClockStyleConfig,
    dialBaseColor: Color,
    primaryInk: Color,
    secondaryInk: Color,
    accentColor: Color,
    rimColor: Color,
    isDarkFace: Boolean
) {
    Canvas(modifier = Modifier.size(dialSize)) {
        val radius = minOf(size.width, size.height) / 2f - 4f
        val center = Offset(size.width / 2f, size.height / 2f)

        // Face background according to faceStyle
        when (cfg.faceStyle) {
            ClockFaceStyle.CLEAN -> {
                drawCircle(color = dialBaseColor, radius = radius, center = center)
            }
            ClockFaceStyle.SUNBURST -> {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = if (isDarkFace) 0.24f else 0.16f),
                            dialBaseColor,
                            dialBaseColor.copy(alpha = 0.98f)
                        ),
                        center = Offset(center.x, center.y - radius * 0.2f),
                        radius = radius * 1.15f
                    ),
                    radius = radius,
                    center = center
                )
            }
            ClockFaceStyle.CONCENTRIC_RINGS -> {
                drawCircle(color = dialBaseColor, radius = radius, center = center)
                drawCircle(
                    color = secondaryInk.copy(alpha = 0.22f),
                    radius = radius * 0.66f,
                    center = center,
                    style = Stroke(width = 1.4f)
                )
                drawCircle(
                    color = accentColor.copy(alpha = 0.25f),
                    radius = radius * 0.38f,
                    center = center,
                    style = Stroke(width = 1.2f)
                )
            }
            ClockFaceStyle.CHRONO_SUBDIALS -> {
                drawCircle(color = dialBaseColor, radius = radius, center = center)
                val subRadius = radius * 0.22f
                val leftSub = Offset(center.x - radius * 0.36f, center.y + radius * 0.04f)
                val rightSub = Offset(center.x + radius * 0.36f, center.y + radius * 0.04f)
                val bottomSub = Offset(center.x, center.y + radius * 0.42f)
                listOf(leftSub, rightSub, bottomSub).forEach { subCenter ->
                    drawCircle(
                        color = if (isDarkFace) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.05f),
                        radius = subRadius,
                        center = subCenter
                    )
                    drawCircle(
                        color = secondaryInk.copy(alpha = 0.36f),
                        radius = subRadius,
                        center = subCenter,
                        style = Stroke(width = 1.3f)
                    )
                    for (t in 0 until 8) {
                        val ang = (t * 45f - 90f) * (PI / 180.0)
                        drawLine(
                            color = secondaryInk.copy(alpha = 0.55f),
                            start = Offset(subCenter.x + (cos(ang) * subRadius * 0.72f).toFloat(), subCenter.y + (sin(ang) * subRadius * 0.72f).toFloat()),
                            end = Offset(subCenter.x + (cos(ang) * subRadius * 0.94f).toFloat(), subCenter.y + (sin(ang) * subRadius * 0.94f).toFloat()),
                            strokeWidth = 1f
                        )
                    }
                }
                // Live sweeping second indicator inside bottom sub-dial
                val subSecAng = ((seconds * 6f) - 90f) * (PI / 180.0)
                drawLine(
                    color = accentColor,
                    start = bottomSub,
                    end = Offset(
                        bottomSub.x + (cos(subSecAng) * subRadius * 0.76f).toFloat(),
                        bottomSub.y + (sin(subSecAng) * subRadius * 0.76f).toFloat()
                    ),
                    strokeWidth = 1.6f,
                    cap = StrokeCap.Round
                )
            }
            ClockFaceStyle.SECTOR_DIAL -> {
                drawCircle(color = dialBaseColor, radius = radius, center = center)
                drawArc(
                    color = accentColor.copy(alpha = 0.16f),
                    startAngle = -90f,
                    sweepAngle = 360f * (seconds / 60f),
                    useCenter = false,
                    topLeft = Offset(center.x - radius * 0.91f, center.y - radius * 0.91f),
                    size = Size(radius * 1.82f, radius * 1.82f),
                    style = Stroke(width = (radius * 0.05f).coerceAtLeast(3f), cap = StrokeCap.Round)
                )
                drawCircle(
                    color = secondaryInk.copy(alpha = 0.25f),
                    radius = radius * 0.74f,
                    center = center,
                    style = Stroke(width = 1.2f)
                )
            }
        }

        // Outer metallic/accent bezel
        drawCircle(
            color = rimColor,
            radius = radius,
            center = center,
            style = Stroke(width = (radius * 0.032f).coerceIn(2.0f, 4.5f))
        )

        // Hour markers
        for (i in 0 until 12) {
            val isCardinal = i % 3 == 0
            if (cfg.hourMarkersStyle == ClockMarkerStyle.MINIMAL_QUARTERS && !isCardinal) continue
            val angleRad = ((i * 30f) - 90f) * (PI / 180.0)
            val cosA = cos(angleRad).toFloat()
            val sinA = sin(angleRad).toFloat()
            when (cfg.hourMarkersStyle) {
                ClockMarkerStyle.TICKS -> {
                    val inner = radius * if (isCardinal) 0.78f else 0.85f
                    val outer = radius * 0.92f
                    drawLine(
                        color = if (isCardinal) primaryInk else secondaryInk.copy(alpha = 0.65f),
                        start = Offset(center.x + cosA * inner, center.y + sinA * inner),
                        end = Offset(center.x + cosA * outer, center.y + sinA * outer),
                        strokeWidth = if (isCardinal) (radius * 0.042f).coerceAtLeast(2.6f) else (radius * 0.02f).coerceAtLeast(1.4f),
                        cap = StrokeCap.Round
                    )
                }
                ClockMarkerStyle.DOTS -> {
                    val dist = radius * 0.86f
                    drawCircle(
                        color = if (isCardinal) accentColor else primaryInk.copy(alpha = 0.72f),
                        radius = if (isCardinal) (radius * 0.042f).coerceAtLeast(2.8f) else (radius * 0.022f).coerceAtLeast(1.6f),
                        center = Offset(center.x + cosA * dist, center.y + sinA * dist)
                    )
                }
                ClockMarkerStyle.BATONS -> {
                    val inner = radius * if (isCardinal) 0.74f else 0.80f
                    val outer = radius * 0.92f
                    drawLine(
                        color = if (isCardinal) accentColor else primaryInk.copy(alpha = 0.82f),
                        start = Offset(center.x + cosA * inner, center.y + sinA * inner),
                        end = Offset(center.x + cosA * outer, center.y + sinA * outer),
                        strokeWidth = if (isCardinal) (radius * 0.058f).coerceAtLeast(3.4f) else (radius * 0.032f).coerceAtLeast(2.0f),
                        cap = StrokeCap.Butt
                    )
                }
                ClockMarkerStyle.MINIMAL_QUARTERS -> {
                    val inner = radius * 0.76f
                    val outer = radius * 0.92f
                    drawLine(
                        color = accentColor,
                        start = Offset(center.x + cosA * inner, center.y + sinA * inner),
                        end = Offset(center.x + cosA * outer, center.y + sinA * outer),
                        strokeWidth = (radius * 0.045f).coerceAtLeast(2.8f),
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        // Numerals (12, 3, 6, 9 or full 1..12 on larger hero dials)
        if (cfg.showNumbers && radius >= 42f) {
            val numberDist = radius * 0.63f
            val step = if (radius >= 90f) 1 else 3
            val paint = Paint().apply {
                isAntiAlias = true
                color = primaryInk.copy(alpha = 0.90f).toArgb()
                textAlign = Paint.Align.CENTER
                textSize = (radius * if (step == 1) 0.16f else 0.21f).coerceIn(10f, 26f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val fm = paint.fontMetrics
            val baselineShift = -(fm.ascent + fm.descent) / 2f
            var i = step
            while (i <= 12) {
                val angleRad = ((i * 30f) - 90f) * (PI / 180.0)
                val tx = center.x + (cos(angleRad) * numberDist).toFloat()
                val ty = center.y + (sin(angleRad) * numberDist).toFloat() + baselineShift
                drawContext.canvas.nativeCanvas.drawText(i.toString(), tx, ty, paint)
                i += step
            }
        }

        // Hour hand
        val hourAngleRad = ((hours * 30f) - 90f) * (PI / 180.0)
        drawStyledHand(
            center = center,
            angleRad = hourAngleRad,
            length = radius * 0.50f,
            baseWidth = (radius * 0.068f).coerceIn(3.8f, 9.5f),
            style = cfg.hourHandStyle,
            color = primaryInk
        )

        // Minute hand
        val minuteAngleRad = ((minutes * 6f) - 90f) * (PI / 180.0)
        drawStyledHand(
            center = center,
            angleRad = minuteAngleRad,
            length = radius * 0.72f,
            baseWidth = (radius * 0.048f).coerceIn(2.6f, 7.0f),
            style = cfg.minuteHandStyle,
            color = primaryInk
        )

        // Second hand (accent)
        if (cfg.showSecondHand) {
            val secondAngleRad = ((seconds * 6f) - 90f) * (PI / 180.0)
            val cosS = cos(secondAngleRad).toFloat()
            val sinS = sin(secondAngleRad).toFloat()
            drawLine(
                color = accentColor,
                start = Offset(center.x - cosS * radius * 0.16f, center.y - sinS * radius * 0.16f),
                end = Offset(center.x + cosS * radius * 0.80f, center.y + sinS * radius * 0.80f),
                strokeWidth = (radius * 0.022f).coerceIn(1.5f, 3.0f),
                cap = StrokeCap.Round
            )
        }

        // Center pin
        drawCircle(color = accentColor, radius = (radius * 0.065f).coerceIn(3.6f, 7.5f), center = center)
        drawCircle(color = dialBaseColor, radius = (radius * 0.026f).coerceIn(1.5f, 3.2f), center = center)
    }
}

private fun DrawScope.drawStyledHand(
    center: Offset,
    angleRad: Double,
    length: Float,
    baseWidth: Float,
    style: ClockHandStyle,
    color: Color
) {
    val cosA = cos(angleRad).toFloat()
    val sinA = sin(angleRad).toFloat()
    val perpX = -sinA
    val perpY = cosA
    val tip = Offset(center.x + cosA * length, center.y + sinA * length)
    val tail = Offset(center.x - cosA * (length * 0.14f), center.y - sinA * (length * 0.14f))

    when (style) {
        ClockHandStyle.BATON -> {
            drawLine(
                color = color,
                start = tail,
                end = tip,
                strokeWidth = baseWidth,
                cap = StrokeCap.Round
            )
        }
        ClockHandStyle.NEEDLE -> {
            drawLine(
                color = color,
                start = tail,
                end = tip,
                strokeWidth = (baseWidth * 0.62f).coerceAtLeast(1.8f),
                cap = StrokeCap.Round
            )
        }
        ClockHandStyle.DAUPHINE -> {
            val mid = Offset(center.x + cosA * (length * 0.25f), center.y + sinA * (length * 0.25f))
            val half = baseWidth * 0.82f
            val path = Path().apply {
                moveTo(tail.x, tail.y)
                lineTo(mid.x + perpX * half, mid.y + perpY * half)
                lineTo(tip.x, tip.y)
                lineTo(mid.x - perpX * half, mid.y - perpY * half)
                close()
            }
            drawPath(path = path, color = color)
        }
        ClockHandStyle.SWORD -> {
            val mid = Offset(center.x + cosA * (length * 0.72f), center.y + sinA * (length * 0.72f))
            val baseHalf = baseWidth * 0.56f
            val shoulderHalf = baseWidth * 0.78f
            val path = Path().apply {
                moveTo(center.x + perpX * baseHalf, center.y + perpY * baseHalf)
                lineTo(mid.x + perpX * shoulderHalf, mid.y + perpY * shoulderHalf)
                lineTo(tip.x, tip.y)
                lineTo(mid.x - perpX * shoulderHalf, mid.y - perpY * shoulderHalf)
                lineTo(center.x - perpX * baseHalf, center.y - perpY * baseHalf)
                close()
            }
            drawPath(path = path, color = color)
        }
        ClockHandStyle.BOLD_AUTO -> {
            drawLine(
                color = color,
                start = tail,
                end = tip,
                strokeWidth = baseWidth * 1.28f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = color.copy(alpha = 0.28f),
                start = center,
                end = Offset(center.x + cosA * (length * 0.65f), center.y + sinA * (length * 0.65f)),
                strokeWidth = baseWidth * 1.7f,
                cap = StrokeCap.Round
            )
        }
    }
}
