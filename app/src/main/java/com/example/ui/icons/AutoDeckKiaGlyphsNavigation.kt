package com.example.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.unit.dp
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

internal object AutoDeckKiaVectorSpec {
    const val SIZE = 24f
    const val STROKE_REGULAR = 1.8f
    const val STROKE_ACTIVE = 2.0f
    const val STROKE_FINE = 1.65f

    private val cache = ConcurrentHashMap<String, ImageVector>()

    fun build(
        name: String,
        block: ImageVector.Builder.() -> Unit
    ): ImageVector = cache.getOrPut(name) {
        ImageVector.Builder(
            name = "AutoDeckKia.$name",
            defaultWidth = SIZE.dp,
            defaultHeight = SIZE.dp,
            viewportWidth = SIZE,
            viewportHeight = SIZE
        ).apply(block).build()
    }
}

internal fun ImageVector.Builder.kiaStroke(
    width: Float = AutoDeckKiaVectorSpec.STROKE_REGULAR,
    alpha: Float = 1f,
    pathData: PathBuilder.() -> Unit
): ImageVector.Builder = addPath(
    pathData = PathBuilder().apply(pathData).nodes,
    pathFillType = PathFillType.NonZero,
    fill = null,
    stroke = SolidColor(Color.Black),
    strokeAlpha = alpha,
    strokeLineWidth = width,
    strokeLineCap = StrokeCap.Round,
    strokeLineJoin = StrokeJoin.Round
)

internal fun ImageVector.Builder.kiaFill(
    alpha: Float = 1f,
    pathData: PathBuilder.() -> Unit
): ImageVector.Builder = addPath(
    pathData = PathBuilder().apply(pathData).nodes,
    pathFillType = PathFillType.NonZero,
    fill = SolidColor(Color.Black),
    fillAlpha = alpha,
    stroke = null
)

internal fun PathBuilder.arcToOval(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    startAngleDegrees: Float,
    sweepAngleDegrees: Float,
    forceMoveTo: Boolean
) {
    val rx = (right - left) / 2f
    val ry = (bottom - top) / 2f
    if (rx <= 0f || ry <= 0f || sweepAngleDegrees == 0f) return
    val cx = left + rx
    val cy = top + ry
    val clampedSweep = sweepAngleDegrees.coerceIn(-359.9f, 359.9f)
    val startRad = Math.toRadians(startAngleDegrees.toDouble())
    val endRad = Math.toRadians((startAngleDegrees + clampedSweep).toDouble())
    if (forceMoveTo) {
        val sx = cx + (rx * cos(startRad)).toFloat()
        val sy = cy + (ry * sin(startRad)).toFloat()
        moveTo(sx, sy)
    }
    val ex = cx + (rx * cos(endRad)).toFloat()
    val ey = cy + (ry * sin(endRad)).toFloat()
    arcTo(
        horizontalEllipseRadius = rx,
        verticalEllipseRadius = ry,
        theta = 0f,
        isMoreThanHalf = abs(clampedSweep) > 180f,
        isPositiveArc = clampedSweep >= 0f,
        x1 = ex,
        y1 = ey
    )
}

internal fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
    moveTo(cx + r, cy)
    arcToOval(cx - r, cy - r, cx + r, cy + r, 0f, 180f, false)
    arcToOval(cx - r, cy - r, cx + r, cy + r, 180f, 180f, false)
    close()
}

internal fun PathBuilder.roundRect(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    r: Float
) {
    val rad = r.coerceAtMost(minOf(right - left, bottom - top) / 2f)
    moveTo(left + rad, top)
    lineTo(right - rad, top)
    arcToOval(right - 2 * rad, top, right, top + 2 * rad, -90f, 90f, false)
    lineTo(right, bottom - rad)
    arcToOval(right - 2 * rad, bottom - 2 * rad, right, bottom, 0f, 90f, false)
    lineTo(left + rad, bottom)
    arcToOval(left, bottom - 2 * rad, left + 2 * rad, bottom, 90f, 90f, false)
    lineTo(left, top + rad)
    arcToOval(left, top, left + 2 * rad, top + 2 * rad, 180f, 90f, false)
    close()
}

/**
 * Original minimal geometric navigation, system, and UI utility glyphs inspired by modern
 * automotive OEM infotainment interfaces (clean 24x24 grid, rounded stroke terminals,
 * consistent monochrome proportions). No proprietary third-party artwork or logos.
 */
object AutoDeckKiaNavGlyphs {

    fun arrowBack(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("arrow_back_$filled") {
        val w = if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR
        kiaStroke(w) {
            moveTo(19f, 12f)
            lineTo(5f, 12f)
            moveTo(11f, 6f)
            lineTo(5f, 12f)
            lineTo(11f, 18f)
        }
    }

    fun arrowForward(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("arrow_forward_$filled") {
        val w = if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR
        kiaStroke(w) {
            moveTo(5f, 12f)
            lineTo(19f, 12f)
            moveTo(13f, 6f)
            lineTo(19f, 12f)
            lineTo(13f, 18f)
        }
    }

    fun chevronLeft(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("chevron_left_$filled") {
        val w = if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR
        kiaStroke(w) {
            moveTo(15f, 6f)
            lineTo(9f, 12f)
            lineTo(15f, 18f)
        }
    }

    fun chevronRight(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("chevron_right_$filled") {
        val w = if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR
        kiaStroke(w) {
            moveTo(9f, 6f)
            lineTo(15f, 12f)
            lineTo(9f, 18f)
        }
    }

    fun chevronUp(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("chevron_up_$filled") {
        val w = if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR
        kiaStroke(w) {
            moveTo(6f, 15f)
            lineTo(12f, 9f)
            lineTo(18f, 15f)
        }
    }

    fun chevronDown(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("chevron_down_$filled") {
        val w = if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR
        kiaStroke(w) {
            moveTo(6f, 9f)
            lineTo(12f, 15f)
            lineTo(18f, 9f)
        }
    }

    fun home(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("home_$filled") {
        val body: PathBuilder.() -> Unit = {
            moveTo(4f, 10.6f)
            quadTo(4f, 9.8f, 4.7f, 9.2f)
            lineTo(10.8f, 4.4f)
            quadTo(12f, 3.5f, 13.2f, 4.4f)
            lineTo(19.3f, 9.2f)
            quadTo(20f, 9.8f, 20f, 10.6f)
            lineTo(20f, 17.8f)
            arcToOval(15.6f, 15.6f, 20f, 20f, 0f, 90f, false)
            lineTo(6.2f, 20f)
            arcToOval(4f, 15.6f, 8.4f, 20f, 90f, 90f, false)
            close()
        }
        if (filled) {
            kiaFill(alpha = 0.24f, pathData = body)
            kiaStroke(AutoDeckKiaVectorSpec.STROKE_ACTIVE, pathData = body)
            kiaFill { roundRect(9.8f, 13.4f, 14.2f, 20f, 1.3f) }
        } else {
            kiaStroke(pathData = body)
            kiaStroke(AutoDeckKiaVectorSpec.STROKE_FINE) {
                moveTo(9.8f, 20f)
                lineTo(9.8f, 14.6f)
                quadTo(9.8f, 13.8f, 10.6f, 13.8f)
                lineTo(13.4f, 13.8f)
                quadTo(14.2f, 13.8f, 14.2f, 14.6f)
                lineTo(14.2f, 20f)
            }
        }
    }

    fun menu(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("menu_$filled") {
        val w = if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR
        kiaStroke(w) {
            moveTo(4.5f, 7f)
            lineTo(19.5f, 7f)
            moveTo(4.5f, 12f)
            lineTo(19.5f, 12f)
            moveTo(4.5f, 17f)
            lineTo(14.5f, 17f)
        }
    }

    fun gridApps(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("grid_apps_$filled") {
        val rects = listOf(
            floatArrayOf(4.2f, 4.2f, 10.2f, 10.2f),
            floatArrayOf(13.8f, 4.2f, 19.8f, 10.2f),
            floatArrayOf(4.2f, 13.8f, 10.2f, 19.8f),
            floatArrayOf(13.8f, 13.8f, 19.8f, 19.8f)
        )
        rects.forEach { (l, t, r, b) ->
            if (filled) {
                kiaFill(alpha = 0.25f) { roundRect(l, t, r, b, 1.8f) }
                kiaStroke(AutoDeckKiaVectorSpec.STROKE_ACTIVE) { roundRect(l, t, r, b, 1.8f) }
            } else {
                kiaStroke { roundRect(l, t, r, b, 1.8f) }
            }
        }
    }

    fun widgets(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("widgets_$filled") {
        if (filled) {
            kiaFill(alpha = 0.25f) {
                roundRect(4f, 4f, 11f, 12.5f, 2f)
                roundRect(13.5f, 4f, 20f, 9f, 2f)
                roundRect(13.5f, 11.5f, 20f, 20f, 2f)
                roundRect(4f, 15f, 11f, 20f, 2f)
            }
        }
        kiaStroke(if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR) {
            roundRect(4f, 4f, 11f, 12.5f, 2f)
            roundRect(13.5f, 4f, 20f, 9f, 2f)
            roundRect(13.5f, 11.5f, 20f, 20f, 2f)
            roundRect(4f, 15f, 11f, 20f, 2f)
        }
    }

    fun search(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("search_$filled") {
        val w = if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR
        if (filled) kiaFill(alpha = 0.14f) { circle(10.8f, 10.8f, 6.3f) }
        kiaStroke(w) {
            circle(10.8f, 10.8f, 6.3f)
            moveTo(15.5f, 15.5f)
            lineTo(19.8f, 19.8f)
        }
    }

    fun close(): ImageVector = AutoDeckKiaVectorSpec.build("close") {
        kiaStroke {
            moveTo(6.5f, 6.5f)
            lineTo(17.5f, 17.5f)
            moveTo(17.5f, 6.5f)
            lineTo(6.5f, 17.5f)
        }
    }

    fun check(): ImageVector = AutoDeckKiaVectorSpec.build("check") {
        kiaStroke(AutoDeckKiaVectorSpec.STROKE_ACTIVE) {
            moveTo(5f, 12.5f)
            lineTo(9.8f, 17.2f)
            lineTo(19.2f, 7.2f)
        }
    }

    fun checkCircle(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("check_circle_$filled") {
        if (filled) {
            kiaFill(alpha = 0.22f) { circle(12f, 12f, 8.5f) }
            kiaStroke(AutoDeckKiaVectorSpec.STROKE_ACTIVE) { circle(12f, 12f, 8.5f) }
        } else {
            kiaStroke { circle(12f, 12f, 8.5f) }
        }
        kiaStroke(if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR) {
            moveTo(8.5f, 12.2f)
            lineTo(11f, 14.8f)
            lineTo(15.8f, 9.6f)
        }
    }

    fun add(): ImageVector = AutoDeckKiaVectorSpec.build("add") {
        kiaStroke {
            moveTo(12f, 5.5f)
            lineTo(12f, 18.5f)
            moveTo(5.5f, 12f)
            lineTo(18.5f, 12f)
        }
    }

    fun minus(): ImageVector = AutoDeckKiaVectorSpec.build("minus") {
        kiaStroke {
            moveTo(5.5f, 12f)
            lineTo(18.5f, 12f)
        }
    }

    fun edit(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("edit_$filled") {
        val pen: PathBuilder.() -> Unit = {
            moveTo(14.5f, 5.2f)
            lineTo(18.8f, 9.5f)
            lineTo(9.2f, 19.1f)
            lineTo(4.6f, 19.6f)
            lineTo(5.1f, 15f)
            close()
        }
        if (filled) kiaFill(alpha = 0.22f, pathData = pen)
        kiaStroke(if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR, pathData = pen)
        kiaStroke(AutoDeckKiaVectorSpec.STROKE_FINE) {
            moveTo(12.6f, 7.1f)
            lineTo(16.9f, 11.4f)
        }
    }

    fun delete(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("delete_$filled") {
        val bin: PathBuilder.() -> Unit = {
            moveTo(6.6f, 7.2f)
            lineTo(17.4f, 7.2f)
            lineTo(16.6f, 18.2f)
            quadTo(16.5f, 19.8f, 14.9f, 19.8f)
            lineTo(9.1f, 19.8f)
            quadTo(7.5f, 19.8f, 7.4f, 18.2f)
            close()
        }
        if (filled) kiaFill(alpha = 0.2f, pathData = bin)
        kiaStroke(pathData = bin)
        kiaStroke {
            moveTo(4.8f, 7.2f)
            lineTo(19.2f, 7.2f)
            moveTo(9.2f, 7.2f)
            lineTo(9.6f, 5f)
            quadTo(9.8f, 4.4f, 10.5f, 4.4f)
            lineTo(13.5f, 4.4f)
            quadTo(14.2f, 4.4f, 14.4f, 5f)
            lineTo(14.8f, 7.2f)
        }
        kiaStroke(AutoDeckKiaVectorSpec.STROKE_FINE) {
            moveTo(10.3f, 10.8f)
            lineTo(10.6f, 16.4f)
            moveTo(13.7f, 10.8f)
            lineTo(13.4f, 16.4f)
        }
    }

    fun refresh(): ImageVector = AutoDeckKiaVectorSpec.build("refresh") {
        kiaStroke {
            arcToOval(4.8f, 4.8f, 19.2f, 19.2f, -35f, 295f, true)
            moveTo(15.2f, 5.2f)
            lineTo(18.6f, 7.8f)
            lineTo(19.6f, 3.8f)
        }
    }

    fun restore(): ImageVector = AutoDeckKiaVectorSpec.build("restore") {
        kiaStroke {
            arcToOval(4.8f, 4.8f, 19.2f, 19.2f, 200f, 290f, true)
            moveTo(4.5f, 5.4f)
            lineTo(5.2f, 9.6f)
            lineTo(9.2f, 8.4f)
        }
        kiaStroke(AutoDeckKiaVectorSpec.STROKE_FINE) {
            moveTo(12f, 8.6f)
            lineTo(12f, 12.2f)
            lineTo(14.8f, 13.8f)
        }
    }

    fun settings(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("settings_$filled") {
        val hex: PathBuilder.() -> Unit = {
            moveTo(12f, 3.6f)
            lineTo(19.3f, 7.8f)
            lineTo(19.3f, 16.2f)
            lineTo(12f, 20.4f)
            lineTo(4.7f, 16.2f)
            lineTo(4.7f, 7.8f)
            close()
        }
        if (filled) kiaFill(alpha = 0.22f, pathData = hex)
        kiaStroke(if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR, pathData = hex)
        kiaStroke(AutoDeckKiaVectorSpec.STROKE_FINE) { circle(12f, 12f, 3.1f) }
    }

    fun tune(): ImageVector = AutoDeckKiaVectorSpec.build("tune") {
        kiaStroke {
            moveTo(4.5f, 7.5f)
            lineTo(13.5f, 7.5f)
            moveTo(17.5f, 7.5f)
            lineTo(19.5f, 7.5f)
            moveTo(4.5f, 16.5f)
            lineTo(7.5f, 16.5f)
            moveTo(11.5f, 16.5f)
            lineTo(19.5f, 16.5f)
            circle(15.5f, 7.5f, 2f)
            circle(9.5f, 16.5f, 2f)
        }
    }

    fun power(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("power_$filled") {
        if (filled) kiaFill(alpha = 0.16f) { circle(12f, 12.6f, 7.8f) }
        kiaStroke(if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR) {
            moveTo(12f, 4.2f)
            lineTo(12f, 11.4f)
            arcToOval(4.8f, 5.2f, 19.2f, 19.6f, -52f, 284f, true)
        }
    }

    fun info(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("info_$filled") {
        if (filled) kiaFill(alpha = 0.2f) { circle(12f, 12f, 8.5f) }
        kiaStroke(if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR) {
            circle(12f, 12f, 8.5f)
            moveTo(12f, 11f)
            lineTo(12f, 16.2f)
        }
        kiaFill { circle(12f, 8f, 1.05f) }
    }

    fun warning(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("warning_$filled") {
        val tri: PathBuilder.() -> Unit = {
            moveTo(12f, 4.2f)
            lineTo(20.1f, 18.8f)
            lineTo(3.9f, 18.8f)
            close()
        }
        if (filled) kiaFill(alpha = 0.22f, pathData = tri)
        kiaStroke(if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR, pathData = tri)
        kiaStroke(AutoDeckKiaVectorSpec.STROKE_FINE) {
            moveTo(12f, 9.6f)
            lineTo(12f, 13.8f)
        }
        kiaFill { circle(12f, 16.3f, 0.95f) }
    }

    fun lock(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("lock_$filled") {
        if (filled) kiaFill(alpha = 0.24f) { roundRect(5.2f, 10.6f, 18.8f, 19.6f, 2.4f) }
        kiaStroke(if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR) {
            roundRect(5.2f, 10.6f, 18.8f, 19.6f, 2.4f)
            moveTo(8.4f, 10.6f)
            lineTo(8.4f, 8.0f)
            arcToOval(8.4f, 4.4f, 15.6f, 11.6f, 180f, 180f, false)
            lineTo(15.6f, 10.6f)
        }
        kiaFill { circle(12f, 14.6f, 1.3f) }
        kiaStroke(AutoDeckKiaVectorSpec.STROKE_FINE) {
            moveTo(12f, 15.6f)
            lineTo(12f, 17f)
        }
    }

    fun unlock(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("unlock_$filled") {
        if (filled) kiaFill(alpha = 0.24f) { roundRect(5.2f, 10.5f, 18.8f, 20f, 2.4f) }
        kiaStroke(if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR) {
            roundRect(5.2f, 10.5f, 18.8f, 20f, 2.4f)
            moveTo(8.3f, 10.5f)
            lineTo(8.3f, 8f)
            arcToOval(8.3f, 4.3f, 15.7f, 11.7f, 180f, 125f, false)
        }
        kiaFill { circle(12f, 15.1f, 1.25f) }
    }

    fun shield(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("shield_$filled") {
        val body: PathBuilder.() -> Unit = {
            moveTo(12f, 3.6f)
            lineTo(19f, 6.4f)
            lineTo(19f, 12.2f)
            quadTo(19f, 17.2f, 12f, 20.6f)
            quadTo(5f, 17.2f, 5f, 12.2f)
            lineTo(5f, 6.4f)
            close()
        }
        if (filled) kiaFill(alpha = 0.22f, pathData = body)
        kiaStroke(if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR, pathData = body)
        kiaStroke(AutoDeckKiaVectorSpec.STROKE_FINE) {
            moveTo(9.2f, 12.2f)
            lineTo(11.2f, 14.2f)
            lineTo(15f, 10f)
        }
    }

    fun star(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("star_$filled") {
        val shape: PathBuilder.() -> Unit = {
            moveTo(12f, 3.8f)
            lineTo(14.5f, 9f)
            lineTo(20.2f, 9.7f)
            lineTo(16f, 13.7f)
            lineTo(17.1f, 19.4f)
            lineTo(12f, 16.6f)
            lineTo(6.9f, 19.4f)
            lineTo(8f, 13.7f)
            lineTo(3.8f, 9.7f)
            lineTo(9.5f, 9f)
            close()
        }
        if (filled) kiaFill(alpha = 0.85f, pathData = shape)
        kiaStroke(if (filled) AutoDeckKiaVectorSpec.STROKE_FINE else AutoDeckKiaVectorSpec.STROKE_REGULAR, pathData = shape)
    }

    fun pin(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("pin_$filled") {
        if (filled) {
            kiaFill(alpha = 0.25f) {
                moveTo(9f, 4.5f)
                lineTo(15f, 4.5f)
                lineTo(14.5f, 10.5f)
                lineTo(17.5f, 13.5f)
                lineTo(6.5f, 13.5f)
                lineTo(9.5f, 10.5f)
                close()
            }
        }
        kiaStroke {
            moveTo(9f, 4.5f)
            lineTo(15f, 4.5f)
            lineTo(14.5f, 10.5f)
            lineTo(17.5f, 13.5f)
            lineTo(6.5f, 13.5f)
            lineTo(9.5f, 10.5f)
            close()
            moveTo(12f, 13.5f)
            lineTo(12f, 20f)
        }
    }

    fun visibility(visible: Boolean = true): ImageVector = AutoDeckKiaVectorSpec.build("visibility_$visible") {
        kiaStroke {
            moveTo(3.2f, 12f)
            quadTo(12f, 4.6f, 20.8f, 12f)
            quadTo(12f, 19.4f, 3.2f, 12f)
            close()
            circle(12f, 12f, 2.7f)
        }
        if (!visible) {
            kiaStroke(AutoDeckKiaVectorSpec.STROKE_ACTIVE) {
                moveTo(4.8f, 19.2f)
                lineTo(19.2f, 4.8f)
            }
        }
    }

    fun upload(): ImageVector = AutoDeckKiaVectorSpec.build("upload") {
        kiaStroke {
            moveTo(12f, 15.2f)
            lineTo(12f, 5.2f)
            moveTo(8.2f, 9f)
            lineTo(12f, 5.2f)
            lineTo(15.8f, 9f)
            moveTo(5f, 15.4f)
            lineTo(5f, 17.6f)
            quadTo(5f, 19.4f, 6.8f, 19.4f)
            lineTo(17.2f, 19.4f)
            quadTo(19f, 19.4f, 19f, 17.6f)
            lineTo(19f, 15.4f)
        }
    }

    fun download(): ImageVector = AutoDeckKiaVectorSpec.build("download") {
        kiaStroke {
            moveTo(12f, 4.5f)
            lineTo(12f, 15f)
            moveTo(7.8f, 10.8f)
            lineTo(12f, 15f)
            lineTo(16.2f, 10.8f)
            moveTo(5f, 16.5f)
            lineTo(5f, 18.8f)
            lineTo(19f, 18.8f)
            lineTo(19f, 16.5f)
        }
    }

    fun externalOpen(): ImageVector = AutoDeckKiaVectorSpec.build("external_open") {
        kiaStroke {
            moveTo(13.5f, 4.8f)
            lineTo(19.2f, 4.8f)
            lineTo(19.2f, 10.5f)
            moveTo(19f, 5f)
            lineTo(11f, 13f)
            moveTo(10.5f, 6.5f)
            lineTo(6.5f, 6.5f)
            arcToOval(4.8f, 6.5f, 8.2f, 9.9f, -90f, -90f, false)
            lineTo(4.8f, 17.5f)
            arcToOval(4.8f, 15.8f, 8.2f, 19.2f, 180f, -90f, false)
            lineTo(15.8f, 19.2f)
            arcToOval(14.1f, 15.8f, 17.5f, 19.2f, 90f, -90f, false)
            lineTo(17.5f, 13.5f)
        }
    }

    fun map(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("map_$filled") {
        val poly: PathBuilder.() -> Unit = {
            moveTo(4.2f, 7.2f)
            quadTo(4.2f, 6.4f, 5f, 6.1f)
            lineTo(9.4f, 4.7f)
            lineTo(14.6f, 6.7f)
            lineTo(19f, 5.1f)
            quadTo(19.8f, 4.8f, 19.8f, 5.7f)
            lineTo(19.8f, 16.8f)
            quadTo(19.8f, 17.6f, 19f, 17.9f)
            lineTo(14.6f, 19.3f)
            lineTo(9.4f, 17.3f)
            lineTo(5f, 18.9f)
            quadTo(4.2f, 19.2f, 4.2f, 18.3f)
            close()
        }
        if (filled) kiaFill(alpha = 0.24f, pathData = poly)
        kiaStroke(if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR, pathData = poly)
        kiaStroke(AutoDeckKiaVectorSpec.STROKE_FINE) {
            moveTo(9.4f, 5.1f)
            lineTo(9.4f, 17.0f)
            moveTo(14.6f, 7.0f)
            lineTo(14.6f, 18.9f)
        }
    }

    fun navigation(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("navigation_$filled") {
        val arrow: PathBuilder.() -> Unit = {
            moveTo(11.3f, 4.9f)
            quadTo(12f, 3.6f, 12.7f, 4.9f)
            lineTo(18.7f, 18.1f)
            quadTo(19.2f, 19.3f, 18f, 18.7f)
            lineTo(12f, 15.8f)
            lineTo(6f, 18.7f)
            quadTo(4.8f, 19.3f, 5.3f, 18.1f)
            close()
        }
        if (filled) kiaFill(alpha = 0.26f, pathData = arrow)
        kiaStroke(if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR, pathData = arrow)
    }

    fun compass(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("compass_$filled") {
        if (filled) kiaFill(alpha = 0.22f) { circle(12f, 12f, 8.2f) }
        kiaStroke(if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR) {
            circle(12f, 12f, 8.2f)
        }
        kiaStroke(AutoDeckKiaVectorSpec.STROKE_FINE) {
            moveTo(15.4f, 8.6f)
            lineTo(13.3f, 13.3f)
            lineTo(8.6f, 15.4f)
            lineTo(10.7f, 10.7f)
            close()
        }
    }

    fun parking(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("parking_$filled") {
        if (filled) kiaFill(alpha = 0.24f) { roundRect(4.2f, 4.2f, 19.8f, 19.8f, 3.8f) }
        kiaStroke(if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR) {
            roundRect(4.2f, 4.2f, 19.8f, 19.8f, 3.8f)
            moveTo(9.4f, 16.5f)
            lineTo(9.4f, 7.6f)
            lineTo(13f, 7.6f)
            arcToOval(10.4f, 7.6f, 15.6f, 12.6f, -90f, 180f, false)
            lineTo(9.4f, 12.6f)
        }
    }

    fun trip(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("trip_$filled") {
        if (filled) kiaFill(alpha = 0.2f) { circle(12f, 12.4f, 7.6f) }
        kiaStroke(if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR) {
            arcToOval(4.4f, 4.8f, 19.6f, 20.0f, 150f, 240f, true)
            moveTo(12f, 12.6f)
            lineTo(15.8f, 8.8f)
        }
        kiaStroke(AutoDeckKiaVectorSpec.STROKE_FINE) {
            moveTo(7.4f, 18.2f)
            lineTo(16.6f, 18.2f)
        }
        kiaFill { circle(12f, 12.8f, 1.45f) }
    }

    fun camera(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("camera_$filled") {
        val body: PathBuilder.() -> Unit = { roundRect(3.8f, 7.2f, 20.2f, 18.8f, 2.6f) }
        if (filled) kiaFill(alpha = 0.22f, pathData = body)
        kiaStroke(if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR, pathData = body)
        kiaStroke(AutoDeckKiaVectorSpec.STROKE_FINE) {
            moveTo(8.5f, 7.2f)
            lineTo(10f, 4.8f)
            lineTo(14f, 4.8f)
            lineTo(15.5f, 7.2f)
            circle(12f, 13f, 3.1f)
        }
    }

    fun palette(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("palette_$filled") {
        if (filled) kiaFill(alpha = 0.2f) { circle(12f, 12f, 8.2f) }
        kiaStroke(if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR) {
            circle(12f, 12f, 8.2f)
        }
        kiaFill { circle(9.2f, 9.4f, 1.2f) }
        kiaFill { circle(14.5f, 9.2f, 1.2f) }
        kiaFill { circle(8.8f, 14f, 1.2f) }
        kiaStroke(AutoDeckKiaVectorSpec.STROKE_FINE) { circle(14.2f, 14.5f, 1.7f) }
    }

    fun image(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("image_$filled") {
        if (filled) kiaFill(alpha = 0.2f) { roundRect(4f, 5f, 20f, 19f, 2.6f) }
        kiaStroke { roundRect(4f, 5f, 20f, 19f, 2.6f) }
        kiaStroke(AutoDeckKiaVectorSpec.STROKE_FINE) {
            moveTo(5.6f, 17f)
            lineTo(10.2f, 12.6f)
            lineTo(13.4f, 15.6f)
            lineTo(16f, 13.2f)
            lineTo(18.6f, 16f)
            circle(9.2f, 9.4f, 1.3f)
        }
    }

    fun sparkles(): ImageVector = AutoDeckKiaVectorSpec.build("sparkles") {
        kiaStroke {
            moveTo(11f, 4.2f)
            quadTo(11.4f, 10.6f, 17.8f, 11f)
            quadTo(11.4f, 11.4f, 11f, 17.8f)
            quadTo(10.6f, 11.4f, 4.2f, 11f)
            quadTo(10.6f, 10.6f, 11f, 4.2f)
            close()
        }
        kiaStroke(AutoDeckKiaVectorSpec.STROKE_FINE) {
            moveTo(18f, 14.8f)
            lineTo(18f, 19.2f)
            moveTo(15.8f, 17f)
            lineTo(20.2f, 17f)
        }
    }

    fun moreVertical(): ImageVector = AutoDeckKiaVectorSpec.build("more_vertical") {
        kiaFill { circle(12f, 6.2f, 1.5f) }
        kiaFill { circle(12f, 12f, 1.5f) }
        kiaFill { circle(12f, 17.8f, 1.5f) }
    }

    fun moreHorizontal(): ImageVector = AutoDeckKiaVectorSpec.build("more_horizontal") {
        kiaFill { circle(6.2f, 12f, 1.5f) }
        kiaFill { circle(12f, 12f, 1.5f) }
        kiaFill { circle(17.8f, 12f, 1.5f) }
    }

    fun sort(): ImageVector = AutoDeckKiaVectorSpec.build("sort") {
        kiaStroke {
            moveTo(4.8f, 7f)
            lineTo(19.2f, 7f)
            moveTo(4.8f, 12f)
            lineTo(14.5f, 12f)
            moveTo(4.8f, 17f)
            lineTo(10f, 17f)
        }
    }

    fun calendar(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("calendar_$filled") {
        if (filled) kiaFill(alpha = 0.2f) { roundRect(4.2f, 6f, 19.8f, 19.6f, 2.4f) }
        kiaStroke {
            roundRect(4.2f, 6f, 19.8f, 19.6f, 2.4f)
            moveTo(4.2f, 10.6f)
            lineTo(19.8f, 10.6f)
            moveTo(8.5f, 4f)
            lineTo(8.5f, 7.6f)
            moveTo(15.5f, 4f)
            lineTo(15.5f, 7.6f)
        }
    }

    fun backspace(): ImageVector = AutoDeckKiaVectorSpec.build("backspace") {
        kiaStroke {
            moveTo(8.5f, 6.2f)
            lineTo(19.6f, 6.2f)
            lineTo(19.6f, 17.8f)
            lineTo(8.5f, 17.8f)
            lineTo(3.8f, 12f)
            close()
            moveTo(11.6f, 9.6f)
            lineTo(16f, 14.4f)
            moveTo(16f, 9.6f)
            lineTo(11.6f, 14.4f)
        }
    }

    fun history(): ImageVector = AutoDeckKiaVectorSpec.build("history") {
        kiaStroke {
            arcToOval(4.6f, 4.6f, 19.4f, 19.4f, 195f, 310f, true)
            moveTo(4.4f, 6.2f)
            lineTo(4.9f, 10.2f)
            lineTo(8.9f, 9.2f)
        }
        kiaStroke(AutoDeckKiaVectorSpec.STROKE_FINE) {
            moveTo(12f, 8.2f)
            lineTo(12f, 12.2f)
            lineTo(15f, 14f)
        }
    }

    fun person(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("person_$filled") {
        if (filled) {
            kiaFill(alpha = 0.24f) { circle(12f, 8.4f, 3.6f) }
            kiaFill(alpha = 0.2f) {
                moveTo(5.2f, 19.4f)
                quadTo(12f, 13.4f, 18.8f, 19.4f)
                close()
            }
        }
        kiaStroke {
            circle(12f, 8.4f, 3.6f)
            moveTo(5.2f, 19.4f)
            quadTo(12f, 13.4f, 18.8f, 19.4f)
        }
    }

    fun locationPin(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("location_pin_$filled") {
        val pinPath: PathBuilder.() -> Unit = {
            moveTo(12f, 20.2f)
            quadTo(5.8f, 14.2f, 5.8f, 9.8f)
            arcToOval(5.8f, 3.6f, 18.2f, 16f, 180f, 180f, false)
            quadTo(18.2f, 14.2f, 12f, 20.2f)
            close()
        }
        if (filled) kiaFill(alpha = 0.24f, pathData = pinPath)
        kiaStroke(if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR, pathData = pinPath)
        kiaStroke(AutoDeckKiaVectorSpec.STROKE_FINE) { circle(12f, 9.8f, 2.2f) }
    }

    fun layers(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("layers_$filled") {
        val top: PathBuilder.() -> Unit = {
            moveTo(12f, 4.4f)
            lineTo(20f, 8.8f)
            lineTo(12f, 13.2f)
            lineTo(4f, 8.8f)
            close()
        }
        if (filled) kiaFill(alpha = 0.25f, pathData = top)
        kiaStroke(pathData = top)
        kiaStroke(AutoDeckKiaVectorSpec.STROKE_FINE) {
            moveTo(4f, 12.8f)
            lineTo(12f, 17.2f)
            lineTo(20f, 12.8f)
            moveTo(4f, 16.4f)
            lineTo(12f, 20.2f)
            lineTo(20f, 16.4f)
        }
    }

    fun arrowUpDown(): ImageVector = AutoDeckKiaVectorSpec.build("arrow_up_down") {
        kiaStroke {
            moveTo(8f, 5.5f)
            lineTo(8f, 18.5f)
            moveTo(5.2f, 8.3f)
            lineTo(8f, 5.5f)
            lineTo(10.8f, 8.3f)
            moveTo(16f, 18.5f)
            lineTo(16f, 5.5f)
            moveTo(13.2f, 15.7f)
            lineTo(16f, 18.5f)
            lineTo(18.8f, 15.7f)
        }
    }

    fun dragHandle(): ImageVector = AutoDeckKiaVectorSpec.build("drag_handle") {
        kiaStroke {
            moveTo(5.5f, 9.5f)
            lineTo(18.5f, 9.5f)
            moveTo(5.5f, 14.5f)
            lineTo(18.5f, 14.5f)
        }
    }

    fun expand(): ImageVector = AutoDeckKiaVectorSpec.build("expand") {
        kiaStroke {
            moveTo(14.5f, 4.8f)
            lineTo(19.2f, 4.8f)
            lineTo(19.2f, 9.5f)
            moveTo(19f, 5f)
            lineTo(13.8f, 10.2f)
            moveTo(9.5f, 19.2f)
            lineTo(4.8f, 19.2f)
            lineTo(4.8f, 14.5f)
            moveTo(5f, 19f)
            lineTo(10.2f, 13.8f)
        }
    }

    /** Automotive OEM emergency siren / beacon glyph. */
    fun emergencySiren(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("emergency_siren_$filled") {
        val dome: PathBuilder.() -> Unit = {
            moveTo(7.4f, 16.2f)
            lineTo(8.1f, 11.1f)
            arcToOval(8.1f, 7.6f, 15.9f, 15.0f, 180f, 180f, false)
            lineTo(16.6f, 16.2f)
            close()
        }
        if (filled) kiaFill(alpha = 0.28f, pathData = dome)
        kiaStroke(if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR, pathData = dome)
        // Base plinth
        kiaStroke(if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR) {
            roundRect(5.2f, 16.2f, 18.8f, 19.4f, 1.4f)
        }
        // Subtle beacon core flash
        kiaStroke(AutoDeckKiaVectorSpec.STROKE_FINE) {
            moveTo(12f, 11.0f)
            lineTo(12f, 13.8f)
            // Radial light rays
            moveTo(12f, 3.8f)
            lineTo(12f, 5.5f)
            moveTo(6.1f, 6.4f)
            lineTo(7.3f, 7.6f)
            moveTo(17.9f, 6.4f)
            lineTo(16.7f, 7.6f)
            moveTo(3.8f, 11.8f)
            lineTo(5.4f, 11.8f)
            moveTo(18.6f, 11.8f)
            lineTo(20.2f, 11.8f)
        }
    }
}
