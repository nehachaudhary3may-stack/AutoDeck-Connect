package com.example.ui.dock

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.dock.UniversalMediaDockKey

/**
 * Crisp custom vector emblems for the 5 core Universal Media Centre integrations when a
 * head unit does not yet have the real app installed. Whenever the real Android app IS
 * installed, its genuine launcher icon (`StyledAppIcon`) is always rendered instead.
 */
@Composable
fun UniversalMediaBrandGlyph(
    coreKey: UniversalMediaDockKey,
    muted: Boolean,
    modifier: Modifier = Modifier
) {
    val alpha = if (muted) 0.72f else 1f
    when (coreKey) {
        UniversalMediaDockKey.ANDROID_AUTO -> {
            Canvas(modifier = modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF1A73E8).copy(alpha = alpha), Color(0xFF0D47A1).copy(alpha = alpha))
                    ),
                    cornerRadius = CornerRadius(w * 0.28f, w * 0.28f)
                )
                // Clean navigation arrowhead symbolizing Android Auto projection
                val nav = Path().apply {
                    moveTo(w * 0.50f, h * 0.19f)
                    lineTo(w * 0.78f, h * 0.76f)
                    lineTo(w * 0.50f, h * 0.63f)
                    lineTo(w * 0.22f, h * 0.76f)
                    close()
                }
                drawPath(path = nav, color = Color.White.copy(alpha = alpha))
            }
        }
        UniversalMediaDockKey.SPOTIFY -> {
            Canvas(modifier = modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF1ED760).copy(alpha = alpha), Color(0xFF159B44).copy(alpha = alpha))
                    ),
                    cornerRadius = CornerRadius(w * 0.28f, w * 0.28f)
                )
                // Three curved acoustic sound arcs
                val dark = Color(0xFF0A1410).copy(alpha = alpha)
                listOf(
                    Triple(0.38f, 0.26f, 0.085f),
                    Triple(0.54f, 0.30f, 0.072f),
                    Triple(0.69f, 0.34f, 0.060f)
                ).forEachIndexed { idx, (yFrac, insetFrac, strokeFrac) ->
                    val y = h * yFrac
                    val arch = h * (0.11f - idx * 0.015f)
                    val path = Path().apply {
                        moveTo(w * (insetFrac - idx * 0.02f), y)
                        quadraticTo(w * 0.50f, y - arch, w * (1f - insetFrac + idx * 0.02f), y + h * 0.02f)
                    }
                    drawPath(
                        path = path,
                        color = dark,
                        style = Stroke(width = w * strokeFrac, cap = StrokeCap.Round)
                    )
                }
            }
        }
        UniversalMediaDockKey.YOUTUBE_MUSIC -> {
            Canvas(modifier = modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFFFF2A2A).copy(alpha = alpha), Color(0xFFB70909).copy(alpha = alpha))
                    ),
                    cornerRadius = CornerRadius(w * 0.28f, w * 0.28f)
                )
                val white = Color.White.copy(alpha = alpha)
                drawCircle(
                    color = white,
                    radius = w * 0.28f,
                    center = Offset(w * 0.5f, h * 0.5f),
                    style = Stroke(width = w * 0.055f)
                )
                val play = Path().apply {
                    moveTo(w * 0.43f, h * 0.37f)
                    lineTo(w * 0.64f, h * 0.50f)
                    lineTo(w * 0.43f, h * 0.63f)
                    close()
                }
                drawPath(path = play, color = white)
            }
        }
        UniversalMediaDockKey.AMAZON_MUSIC -> {
            Canvas(modifier = modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF00A8E1).copy(alpha = alpha), Color(0xFF0A4E78).copy(alpha = alpha))
                    ),
                    cornerRadius = CornerRadius(w * 0.28f, w * 0.28f)
                )
                val white = Color.White.copy(alpha = alpha)
                // Clean curved smile arc + minimal wave bars
                val smile = Path().apply {
                    moveTo(w * 0.24f, h * 0.60f)
                    quadraticTo(w * 0.50f, h * 0.80f, w * 0.76f, h * 0.56f)
                }
                drawPath(
                    path = smile,
                    color = white,
                    style = Stroke(width = w * 0.07f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                // Minimal arrowhead tick
                val tip = Path().apply {
                    moveTo(w * 0.68f, h * 0.53f)
                    lineTo(w * 0.78f, h * 0.55f)
                    lineTo(w * 0.74f, h * 0.65f)
                }
                drawPath(
                    path = tip,
                    color = white,
                    style = Stroke(width = w * 0.055f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                // Stylized 'a' wave crest bars
                drawRoundRect(
                    color = white,
                    topLeft = Offset(w * 0.34f, h * 0.30f),
                    size = Size(w * 0.08f, h * 0.22f),
                    cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
                )
                drawRoundRect(
                    color = white,
                    topLeft = Offset(w * 0.46f, h * 0.22f),
                    size = Size(w * 0.08f, h * 0.30f),
                    cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
                )
                drawRoundRect(
                    color = white,
                    topLeft = Offset(w * 0.58f, h * 0.32f),
                    size = Size(w * 0.08f, h * 0.18f),
                    cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
                )
            }
        }
        UniversalMediaDockKey.APPLE_CARPLAY -> {
            Canvas(modifier = modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFF334155).copy(alpha = alpha), Color(0xFF0F172A).copy(alpha = alpha))
                    ),
                    cornerRadius = CornerRadius(w * 0.28f, w * 0.28f)
                )
                val white = Color.White.copy(alpha = alpha)
                // CarPlay-inspired clean play-in-rounded-screen emblem
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.22f * alpha),
                    topLeft = Offset(w * 0.19f, h * 0.24f),
                    size = Size(w * 0.62f, h * 0.52f),
                    cornerRadius = CornerRadius(w * 0.13f, w * 0.13f),
                    style = Stroke(width = w * 0.055f)
                )
                val play = Path().apply {
                    moveTo(w * 0.42f, h * 0.36f)
                    lineTo(w * 0.63f, h * 0.50f)
                    lineTo(w * 0.42f, h * 0.64f)
                    close()
                }
                drawPath(path = play, color = white)
                // Subtle side dock indicator bar symbolizing CarPlay projection
                drawRoundRect(
                    color = white.copy(alpha = 0.85f),
                    topLeft = Offset(w * 0.25f, h * 0.34f),
                    size = Size(w * 0.07f, h * 0.32f),
                    cornerRadius = CornerRadius(w * 0.035f, w * 0.035f)
                )
            }
        }
    }
}
