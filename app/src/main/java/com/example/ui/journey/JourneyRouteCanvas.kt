package com.example.ui.journey

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.journey.JourneyJournalMath
import com.example.journey.JourneyRoutePoint
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import kotlin.math.cos
import kotlin.math.max

/**
 * Offline-native Jetpack Compose Canvas renderer for recorded GPS journey routes.
 * Never fabricates paths: when fewer than 2 real GPS coordinates exist, it displays
 * an honest empty-route notice instead of a placeholder line.
 */
@Composable
fun JourneyRouteCanvas(
    routePoints: List<JourneyRoutePoint>,
    modifier: Modifier = Modifier,
    heightDp: Int = 200
) {
    val palette = LocalAutoDeckTheme.current

    if (routePoints.size < 2) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = palette.panelElevated,
            border = BorderStroke(1.dp, palette.borderSubtle),
            modifier = modifier
                .fillMaxWidth()
                .height(heightDp.dp)
                .testTag("journey_route_unavailable_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.map(),
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(32.dp)
                )
                Text(
                    text = "No GPS route recorded",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    modifier = Modifier.padding(top = 8.dp)
                )
                Text(
                    text = "Route preview appears automatically when at least 2 trusted GPS fixes are saved.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
        return
    }

    val startPoint = routePoints.first()
    val endPoint = routePoints.last()
    val bounds = remember(routePoints) {
        val minLat = routePoints.minOf { it.latitude }
        val maxLat = routePoints.maxOf { it.latitude }
        val minLon = routePoints.minOf { it.longitude }
        val maxLon = routePoints.maxOf { it.longitude }
        val midLatRad = Math.toRadians((minLat + maxLat) * 0.5)
        val cosLat = max(0.2, cos(midLatRad))
        RouteBounds(minLat, maxLat, minLon, maxLon, cosLat)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.panelElevated,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .testTag("journey_route_canvas")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 28.dp)
            ) {
                val gridColor = palette.borderSubtle.copy(alpha = 0.55f)
                val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 8f), 0f)
                for (i in 1..3) {
                    val y = size.height * i / 4f
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1f,
                        pathEffect = dash
                    )
                    val x = size.width * i / 4f
                    drawLine(
                        color = gridColor,
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 1f,
                        pathEffect = dash
                    )
                }

                val rawWidth = ((bounds.maxLon - bounds.minLon) * bounds.cosLat).coerceAtLeast(1e-6)
                val rawHeight = (bounds.maxLat - bounds.minLat).coerceAtLeast(1e-6)
                val scale = minOf(size.width / rawWidth, size.height / rawHeight)
                val drawnWidth = (rawWidth * scale).toFloat()
                val drawnHeight = (rawHeight * scale).toFloat()
                val offsetX = (size.width - drawnWidth) / 2f
                val offsetY = (size.height - drawnHeight) / 2f

                fun toOffset(pt: JourneyRoutePoint): Offset {
                    val x = offsetX + (((pt.longitude - bounds.minLon) * bounds.cosLat) * scale).toFloat()
                    val y = offsetY + (drawnHeight - ((pt.latitude - bounds.minLat) * scale).toFloat())
                    return Offset(x, y)
                }

                val path = Path()
                routePoints.forEachIndexed { idx, pt ->
                    val o = toOffset(pt)
                    if (idx == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
                }

                // Soft glow under the route line
                drawPath(
                    path = path,
                    color = palette.accent.copy(alpha = 0.28f),
                    style = Stroke(width = 14f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                // Primary crisp route polyline
                drawPath(
                    path = path,
                    color = palette.accent,
                    style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                val startOffset = toOffset(startPoint)
                val endOffset = toOffset(endPoint)

                // Start marker (green)
                drawCircle(color = palette.panelElevated, radius = 10f, center = startOffset)
                drawCircle(color = palette.statusGreen, radius = 7f, center = startOffset)

                // End marker (accent)
                drawCircle(color = palette.panelElevated, radius = 11f, center = endOffset)
                drawCircle(color = palette.accent, radius = 7f, center = endOffset)
            }

            // Corner metadata pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Offline GPS Route",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
                Text(
                    text = "${routePoints.size} pts",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = palette.accent
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Start: ${JourneyJournalMath.formatCoordinate(startPoint.latitude)}, ${JourneyJournalMath.formatCoordinate(startPoint.longitude)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = palette.statusGreen
                )
                Text(
                    text = "End: ${JourneyJournalMath.formatCoordinate(endPoint.latitude)}, ${JourneyJournalMath.formatCoordinate(endPoint.longitude)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = palette.accent
                )
            }
        }
    }
}

private data class RouteBounds(
    val minLat: Double,
    val maxLat: Double,
    val minLon: Double,
    val maxLon: Double,
    val cosLat: Double
)
