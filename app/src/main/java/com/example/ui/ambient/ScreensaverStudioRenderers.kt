package com.example.ui.ambient

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.system.SystemStatusState
import com.example.ui.theme.AutoDeckPalette
import com.example.ui.theme.PlusJakartaSansFamily
import com.example.ui.theme.ThemeDecorativeBackground
import java.io.File
import java.time.LocalTime
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

fun decodeScreensaverPhoto(path: String): ImageBitmap? {
    if (path.isBlank()) return null
    return runCatching {
        val file = File(path)
        if (!file.exists() || file.length() == 0L) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sampleSize = 1
        while (bounds.outWidth / sampleSize > 1600 || bounds.outHeight / sampleSize > 1000) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        BitmapFactory.decodeFile(file.absolutePath, opts)?.asImageBitmap()
    }.getOrNull()
}

@Composable
fun ScreensaverBackdropLayer(
    studioConfig: ScreensaverStudioConfig,
    ssPalette: ScreensaverThemePalette,
    appPalette: AutoDeckPalette,
    modifier: Modifier = Modifier
) {
    val customBitmap = remember(studioConfig.customPhotoPath) {
        decodeScreensaverPhoto(studioConfig.customPhotoPath)
    }
    val dimAlpha = (studioConfig.photoDimPercent.coerceIn(0, 80) / 100f)
    val effectiveBackground = when {
        studioConfig.backgroundStyle == ScreensaverBackgroundStyle.CUSTOM_PHOTO && customBitmap != null ->
            ScreensaverBackgroundStyle.CUSTOM_PHOTO
        studioConfig.visualMode == ScreensaverVisualMode.PHOTO_SHOWCASE &&
            studioConfig.backgroundStyle == ScreensaverBackgroundStyle.THEME_DEFAULT ->
            if (customBitmap != null) ScreensaverBackgroundStyle.CUSTOM_PHOTO else ScreensaverBackgroundStyle.CRETA_SILHOUETTE
        else -> studioConfig.backgroundStyle
    }

    Box(modifier = modifier.fillMaxSize()) {
        when (effectiveBackground) {
            ScreensaverBackgroundStyle.CUSTOM_PHOTO -> {
                if (customBitmap != null) {
                    Image(
                        bitmap = customBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("screensaver_custom_photo_bg")
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = dimAlpha))
                    )
                }
            }

            ScreensaverBackgroundStyle.CRETA_SILHOUETTE -> {
                Image(
                    painter = painterResource(id = R.drawable.img_vehicle_creta),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = (dimAlpha * 0.65f).coerceAtLeast(0.18f)),
                                    Color.Black.copy(alpha = (dimAlpha + 0.25f).coerceAtMost(0.88f))
                                )
                            )
                        )
                )
            }

            ScreensaverBackgroundStyle.OBSIDIAN_VOID -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                if (ssPalette.mode == ResolvedScreensaverTheme.DARK) {
                                    listOf(Color(0xFF030407), Color(0xFF07090F))
                                } else {
                                    listOf(Color(0xFFECE5D8), Color(0xFFDDD2BE))
                                }
                            )
                        )
                )
            }

            ScreensaverBackgroundStyle.EARTH_HORIZON -> {
                Image(
                    painter = painterResource(id = R.drawable.img_ambient_earth_bg_1796554455463),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(if (ssPalette.mode == ResolvedScreensaverTheme.DARK) 0.85f else 0.55f)
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    ssPalette.bgTop.copy(alpha = 0.28f + dimAlpha * 0.35f),
                                    ssPalette.bgBottom.copy(alpha = 0.42f + dimAlpha * 0.4f)
                                )
                            )
                        )
                )
            }

            ScreensaverBackgroundStyle.GOLDEN_WAVE -> {
                Image(
                    painter = painterResource(id = R.drawable.ambient_golden_wave_bg),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(if (ssPalette.mode == ResolvedScreensaverTheme.DARK) 0.42f else 0.24f)
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    ssPalette.bgTop.copy(alpha = 0.45f),
                                    ssPalette.bgBottom.copy(alpha = 0.62f)
                                )
                            )
                        )
                )
            }

            ScreensaverBackgroundStyle.THEME_DEFAULT -> {
                if (ssPalette.mode == ResolvedScreensaverTheme.DARK) {
                    if (studioConfig.visualMode != ScreensaverVisualMode.MINIMALIST_CLOCK &&
                        studioConfig.digitalClockStyle != DynamicClockStyle.OLED_MINIMAL
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_ambient_earth_bg_1796554455463),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .alpha(0.76f)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        ssPalette.bgTop.copy(
                                            alpha = if (studioConfig.visualMode == ScreensaverVisualMode.MINIMALIST_CLOCK ||
                                                studioConfig.digitalClockStyle == DynamicClockStyle.OLED_MINIMAL
                                            ) 0.96f else 0.52f
                                        ),
                                        ssPalette.bgBottom.copy(
                                            alpha = if (studioConfig.visualMode == ScreensaverVisualMode.MINIMALIST_CLOCK ||
                                                studioConfig.digitalClockStyle == DynamicClockStyle.OLED_MINIMAL
                                            ) 0.98f else 0.68f
                                        )
                                    )
                                )
                            )
                    )
                    if (studioConfig.visualMode == ScreensaverVisualMode.CLASSIC_DIGITAL &&
                        studioConfig.digitalClockStyle == DynamicClockStyle.HYUNDAI_HORIZON
                    ) {
                        ThemeDecorativeBackground(palette = appPalette, intensity = 0.42f)
                    }
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.ambient_golden_wave_bg),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(0.18f)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(ssPalette.accentGlow, Color.Transparent)
                                )
                            )
                    )
                }
            }
        }
    }
}

@Composable
fun AnalogScreensaverClock(
    systemStatus: SystemStatusState,
    ssPalette: ScreensaverThemePalette,
    currentSecond: Int,
    showSeconds: Boolean,
    showDate: Boolean,
    showNumerals: Boolean,
    dialSize: Dp,
    tapToExitEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val now = remember(currentSecond, systemStatus.formattedTime) { LocalTime.now() }
    val hour = now.hour % 12
    val minute = now.minute

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(dialSize)
                .testTag("screensaver_analog_dial")
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val radius = size.minDimension / 2f
                val center = Offset(size.width / 2f, size.height / 2f)

                // Outer face & bezel
                drawCircle(
                    color = ssPalette.cardSurface.copy(alpha = 0.88f),
                    radius = radius,
                    center = center
                )
                drawCircle(
                    color = ssPalette.cardBorder,
                    radius = radius - 2.dp.toPx(),
                    center = center,
                    style = Stroke(width = 3.dp.toPx())
                )
                drawCircle(
                    color = ssPalette.accent.copy(alpha = 0.25f),
                    radius = radius - 10.dp.toPx(),
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )

                // Hour & minute ticks
                for (i in 0 until 60) {
                    val angleRad = (i * 6.0 - 90.0) * PI / 180.0
                    val isMajor = i % 5 == 0
                    val innerR = radius * if (isMajor) 0.80f else 0.88f
                    val outerR = radius * 0.93f
                    val start = Offset(
                        x = center.x + (innerR * cos(angleRad)).toFloat(),
                        y = center.y + (innerR * sin(angleRad)).toFloat()
                    )
                    val end = Offset(
                        x = center.x + (outerR * cos(angleRad)).toFloat(),
                        y = center.y + (outerR * sin(angleRad)).toFloat()
                    )
                    drawLine(
                        color = if (isMajor) ssPalette.clockColor else ssPalette.secondaryText.copy(alpha = 0.45f),
                        start = start,
                        end = end,
                        strokeWidth = if (isMajor) 3.dp.toPx() else 1.4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Cardinal numerals
                if (showNumerals) {
                    val textPaint = android.graphics.Paint().apply {
                        isAntiAlias = true
                        textAlign = android.graphics.Paint.Align.CENTER
                        color = ssPalette.clockColor.toArgb()
                        textSize = (radius * 0.19f).coerceAtLeast(14f)
                        typeface = android.graphics.Typeface.create(
                            android.graphics.Typeface.SANS_SERIF,
                            android.graphics.Typeface.BOLD
                        )
                    }
                    val numRadius = radius * 0.65f
                    val cardinals = listOf(12 to -90.0, 3 to 0.0, 6 to 90.0, 9 to 180.0)
                    cardinals.forEach { (num, deg) ->
                        val rad = deg * PI / 180.0
                        val tx = center.x + (numRadius * cos(rad)).toFloat()
                        val ty = center.y + (numRadius * sin(rad)).toFloat() - (textPaint.descent() + textPaint.ascent()) / 2f
                        drawContext.canvas.nativeCanvas.drawText(num.toString(), tx, ty, textPaint)
                    }
                }

                // Hour hand
                val hourAngle = ((hour + minute / 60.0) * 30.0 - 90.0) * PI / 180.0
                drawLine(
                    color = ssPalette.clockColor,
                    start = center,
                    end = Offset(
                        center.x + (radius * 0.48f * cos(hourAngle)).toFloat(),
                        center.y + (radius * 0.48f * sin(hourAngle)).toFloat()
                    ),
                    strokeWidth = 6.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // Minute hand
                val minAngle = ((minute + currentSecond / 60.0) * 6.0 - 90.0) * PI / 180.0
                drawLine(
                    color = ssPalette.clockColor.copy(alpha = 0.92f),
                    start = center,
                    end = Offset(
                        center.x + (radius * 0.68f * cos(minAngle)).toFloat(),
                        center.y + (radius * 0.68f * sin(minAngle)).toFloat()
                    ),
                    strokeWidth = 4.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // Second hand (stepping once/sec for lightweight Android 10 performance)
                if (showSeconds) {
                    val secAngle = (currentSecond * 6.0 - 90.0) * PI / 180.0
                    drawLine(
                        color = ssPalette.accent,
                        start = Offset(
                            center.x - (radius * 0.14f * cos(secAngle)).toFloat(),
                            center.y - (radius * 0.14f * sin(secAngle)).toFloat()
                        ),
                        end = Offset(
                            center.x + (radius * 0.78f * cos(secAngle)).toFloat(),
                            center.y + (radius * 0.78f * sin(secAngle)).toFloat()
                        ),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Center cap
                drawCircle(color = ssPalette.accent, radius = 6.dp.toPx(), center = center)
                drawCircle(color = ssPalette.bgTop, radius = 2.5.dp.toPx(), center = center)
            }
        }

        if (showDate && systemStatus.formattedDate.isNotBlank()) {
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "${systemStatus.formattedDate}  •  ${systemStatus.formattedTime}",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = PlusJakartaSansFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = ssPalette.secondaryText,
                maxLines = 1,
                modifier = Modifier.testTag("ambient_date_text")
            )
        }
        if (tapToExitEnabled) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.ambient_tap_to_exit_hint),
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.6.sp),
                color = ssPalette.secondaryText.copy(alpha = 0.65f)
            )
        }
    }
}

@Composable
fun MinimalistScreensaverClock(
    systemStatus: SystemStatusState,
    ssPalette: ScreensaverThemePalette,
    currentSecond: Int,
    showSeconds: Boolean,
    showDate: Boolean,
    clockFontSp: Float,
    tapToExitEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.testTag("screensaver_minimalist_clock")
        ) {
            Text(
                text = systemStatus.formattedTime,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFamily = PlusJakartaSansFamily,
                    fontSize = clockFontSp.sp,
                    fontWeight = FontWeight.ExtraLight,
                    letterSpacing = 2.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = ssPalette.clockColor,
                maxLines = 1,
                modifier = Modifier.testTag("ambient_clock_text")
            )
            if (showSeconds) {
                Text(
                    text = String.format(Locale.US, ":%02d", currentSecond),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = PlusJakartaSansFamily,
                        fontWeight = FontWeight.Light,
                        fontFeatureSettings = "tnum"
                    ),
                    color = ssPalette.accent,
                    modifier = Modifier.padding(start = 6.dp, bottom = 14.dp)
                )
            }
        }
        if (showDate && systemStatus.formattedDate.isNotBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = systemStatus.formattedDate,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = PlusJakartaSansFamily,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = 1.sp
                ),
                color = ssPalette.secondaryText.copy(alpha = 0.78f),
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("ambient_date_text")
            )
        }
        if (tapToExitEnabled) {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.ambient_tap_to_exit_hint),
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.6.sp),
                color = ssPalette.secondaryText.copy(alpha = 0.45f)
            )
        }
    }
}

@Composable
fun PhotoScreensaverLayout(
    systemStatus: SystemStatusState,
    ssPalette: ScreensaverThemePalette,
    currentSecond: Int,
    showSeconds: Boolean,
    showDate: Boolean,
    showClockOverlay: Boolean,
    vehicleLabel: String,
    tapToExitEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val shadow = remember {
        Shadow(color = Color.Black.copy(alpha = 0.6f), offset = Offset(0f, 3f), blurRadius = 10f)
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(28.dp)
            .testTag("screensaver_photo_layout")
    ) {
        if (showClockOverlay) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color.Black.copy(alpha = 0.46f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                modifier = Modifier.align(Alignment.BottomStart)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = systemStatus.formattedTime,
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontFamily = PlusJakartaSansFamily,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                                shadow = shadow
                            ),
                            color = Color.White,
                            maxLines = 1,
                            modifier = Modifier.testTag("ambient_clock_text")
                        )
                        if (showSeconds) {
                            Text(
                                text = String.format(Locale.US, ":%02d", currentSecond),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = PlusJakartaSansFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = ssPalette.accent,
                                modifier = Modifier.padding(start = 6.dp, bottom = 6.dp)
                            )
                        }
                    }
                    if (showDate && systemStatus.formattedDate.isNotBlank()) {
                        Text(
                            text = listOfNotNull(
                                systemStatus.formattedDate,
                                vehicleLabel.takeIf { it.isNotBlank() }
                            ).joinToString("  •  "),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = PlusJakartaSansFamily,
                                fontWeight = FontWeight.Medium
                            ),
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("ambient_date_text")
                        )
                    }
                    if (tapToExitEnabled) {
                        Text(
                            text = stringResource(R.string.ambient_tap_to_exit_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.65f)
                        )
                    }
                }
            }
        }
    }
}
