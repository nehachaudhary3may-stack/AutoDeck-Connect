package com.example.ui.icons

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder

/**
 * Original minimal geometric vehicle, connectivity, climate, and media glyphs inspired by modern
 * automotive OEM infotainment interfaces (clean 24x24 grid, rounded stroke terminals,
 * consistent monochrome proportions). No proprietary third-party artwork or logos.
 */
object AutoDeckKiaVehicleMediaGlyphs {

    fun car(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("car_$filled") {
        val cabin: PathBuilder.() -> Unit = {
            moveTo(5.4f, 11.1f)
            lineTo(7.1f, 6.9f)
            quadTo(7.6f, 5.8f, 8.9f, 5.8f)
            lineTo(15.1f, 5.8f)
            quadTo(16.4f, 5.8f, 16.9f, 6.9f)
            lineTo(18.6f, 11.1f)
            quadTo(19.8f, 11.5f, 19.8f, 12.8f)
            lineTo(19.8f, 15.8f)
            quadTo(19.8f, 16.8f, 18.7f, 16.8f)
            lineTo(5.3f, 16.8f)
            quadTo(4.2f, 16.8f, 4.2f, 15.8f)
            lineTo(4.2f, 12.8f)
            quadTo(4.2f, 11.5f, 5.4f, 11.1f)
            close()
        }
        if (filled) kiaFill(alpha = 0.24f, pathData = cabin)
        kiaStroke(if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR, pathData = cabin)
        kiaStroke(AutoDeckKiaVectorSpec.STROKE_FINE) {
            moveTo(5.5f, 11.1f)
            lineTo(18.5f, 11.1f)
            moveTo(5.8f, 16.8f)
            lineTo(5.8f, 18.2f)
            quadTo(5.8f, 18.8f, 6.4f, 18.8f)
            lineTo(7.6f, 18.8f)
            quadTo(8.2f, 18.8f, 8.2f, 18.2f)
            lineTo(8.2f, 16.8f)
            moveTo(15.8f, 16.8f)
            lineTo(15.8f, 18.2f)
            quadTo(15.8f, 18.8f, 16.4f, 18.8f)
            lineTo(17.6f, 18.8f)
            quadTo(18.2f, 18.8f, 18.2f, 18.2f)
            lineTo(18.2f, 16.8f)
        }
        kiaFill { circle(7.7f, 13.9f, 1.05f) }
        kiaFill { circle(16.3f, 13.9f, 1.05f) }
    }

    fun wrench(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("wrench_$filled") {
        if (filled) kiaFill(alpha = 0.2f) { circle(15.6f, 8.2f, 3.6f) }
        kiaStroke {
            moveTo(14.3f, 10.6f)
            lineTo(7.4f, 17.6f)
            quadTo(5.8f, 19.2f, 4.7f, 18.1f)
            quadTo(3.6f, 17.0f, 5.2f, 15.4f)
            lineTo(12.2f, 8.5f)
            moveTo(14.2f, 4.6f)
            lineTo(12.8f, 6.2f)
            quadTo(12.2f, 6.9f, 12.2f, 8.5f)
            moveTo(14.3f, 10.6f)
            quadTo(16.1f, 11.4f, 17.9f, 10.0f)
            quadTo(19.6f, 8.5f, 19.0f, 6.1f)
            lineTo(16.8f, 8.3f)
            quadTo(16.2f, 8.8f, 15.5f, 8.1f)
            quadTo(14.8f, 7.4f, 15.3f, 6.8f)
            lineTo(17.5f, 4.6f)
            quadTo(15.7f, 3.9f, 14.2f, 4.6f)
        }
    }

    fun document(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("document_$filled") {
        val page: PathBuilder.() -> Unit = {
            moveTo(7.6f, 4.2f)
            lineTo(14.4f, 4.2f)
            lineTo(18.0f, 7.8f)
            lineTo(18.0f, 18.2f)
            quadTo(18.0f, 19.8f, 16.4f, 19.8f)
            lineTo(7.6f, 19.8f)
            quadTo(6.0f, 19.8f, 6.0f, 18.2f)
            lineTo(6.0f, 5.8f)
            quadTo(6.0f, 4.2f, 7.6f, 4.2f)
            close()
        }
        if (filled) kiaFill(alpha = 0.22f, pathData = page)
        kiaStroke(pathData = page)
        kiaStroke(AutoDeckKiaVectorSpec.STROKE_FINE) {
            moveTo(14.0f, 4.4f)
            lineTo(14.0f, 7.8f)
            lineTo(17.8f, 7.8f)
            moveTo(9.0f, 11.8f)
            lineTo(15.0f, 11.8f)
            moveTo(9.0f, 15.2f)
            lineTo(13.6f, 15.2f)
        }
    }

    fun climate(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("climate_$filled") {
        if (filled) kiaFill(alpha = 0.2f) { circle(12f, 12f, 3.4f) }
        kiaStroke(if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR) {
            // Vertical & two 60-degree axes (balanced automotive snowflake)
            moveTo(12f, 4.2f)
            lineTo(12f, 19.8f)
            moveTo(5.2f, 8.1f)
            lineTo(18.8f, 15.9f)
            moveTo(18.8f, 8.1f)
            lineTo(5.2f, 15.9f)
        }
        kiaStroke(AutoDeckKiaVectorSpec.STROKE_FINE) {
            // Top & bottom chevrons
            moveTo(9.8f, 6.0f)
            lineTo(12f, 7.8f)
            lineTo(14.2f, 6.0f)
            moveTo(9.8f, 18.0f)
            lineTo(12f, 16.2f)
            lineTo(14.2f, 18.0f)
            // Left chevrons
            moveTo(5.6f, 10.6f)
            lineTo(8.0f, 9.7f)
            lineTo(7.4f, 7.2f)
            moveTo(5.6f, 13.4f)
            lineTo(8.0f, 14.3f)
            lineTo(7.4f, 16.8f)
            // Right chevrons
            moveTo(18.4f, 10.6f)
            lineTo(16.0f, 9.7f)
            lineTo(16.6f, 7.2f)
            moveTo(18.4f, 13.4f)
            lineTo(16.0f, 14.3f)
            lineTo(16.6f, 16.8f)
        }
    }

    fun cloud(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("cloud_$filled") {
        // Mathematically smooth tangent cloud silhouette (zero arc discontinuities)
        val body: PathBuilder.() -> Unit = {
            moveTo(7.4f, 17.6f)
            lineTo(16.8f, 17.6f)
            curveTo(19.0f, 17.6f, 20.4f, 16.0f, 20.4f, 14.0f)
            curveTo(20.4f, 12.1f, 19.0f, 10.7f, 17.1f, 10.5f)
            curveTo(16.4f, 7.8f, 14.2f, 6.0f, 11.6f, 6.0f)
            curveTo(8.5f, 6.0f, 6.2f, 8.2f, 6.0f, 11.1f)
            curveTo(4.5f, 11.6f, 3.6f, 12.9f, 3.6f, 14.4f)
            curveTo(3.6f, 16.3f, 5.2f, 17.6f, 7.4f, 17.6f)
            close()
        }
        if (filled) kiaFill(alpha = 0.24f, pathData = body)
        kiaStroke(if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR, pathData = body)
    }

    fun clock(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("clock_$filled") {
        if (filled) kiaFill(alpha = 0.22f) { circle(12f, 12f, 8.2f) }
        kiaStroke(if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR) {
            circle(12f, 12f, 8.2f)
            moveTo(12f, 7.4f)
            lineTo(12f, 12.1f)
            lineTo(15.4f, 14.0f)
        }
    }

    fun bluetooth(connected: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("bluetooth_$connected") {
        val xShift = if (connected) -0.8f else 0f
        kiaStroke(if (connected) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR) {
            moveTo(7.4f + xShift, 8.2f)
            lineTo(16.2f + xShift, 15.8f)
            lineTo(11.8f + xShift, 19.6f)
            lineTo(11.8f + xShift, 4.4f)
            lineTo(16.2f + xShift, 8.2f)
            lineTo(7.4f + xShift, 15.8f)
        }
        if (connected) {
            kiaFill { circle(18.6f, 12f, 1.3f) }
        }
    }

    fun wifi(connected: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("wifi_$connected") {
        kiaStroke(if (connected) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR) {
            moveTo(4.0f, 9.8f)
            quadTo(12f, 3.6f, 20.0f, 9.8f)
            moveTo(7.0f, 13.0f)
            quadTo(12f, 9.0f, 17.0f, 13.0f)
            moveTo(9.9f, 16.0f)
            quadTo(12f, 14.2f, 14.1f, 16.0f)
        }
        kiaFill { circle(12f, 18.6f, 1.35f) }
    }

    fun phone(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("phone_$filled") {
        // Smooth Material-Symbols-grade rounded handset silhouette
        val handset: PathBuilder.() -> Unit = {
            moveTo(6.6f, 4.6f)
            lineTo(8.8f, 4.6f)
            quadTo(9.8f, 4.6f, 10.1f, 5.6f)
            lineTo(10.8f, 8.2f)
            quadTo(11.0f, 9.1f, 10.2f, 9.7f)
            lineTo(8.9f, 10.7f)
            curveTo(9.9f, 12.7f, 11.3f, 14.1f, 13.3f, 15.1f)
            lineTo(14.3f, 13.8f)
            quadTo(14.9f, 13.0f, 15.8f, 13.2f)
            lineTo(18.4f, 13.9f)
            quadTo(19.4f, 14.2f, 19.4f, 15.2f)
            lineTo(19.4f, 17.4f)
            curveTo(19.4f, 18.7f, 18.3f, 19.6f, 17.0f, 19.4f)
            curveTo(10.2f, 18.6f, 5.4f, 13.8f, 4.6f, 7.0f)
            curveTo(4.4f, 5.7f, 5.3f, 4.6f, 6.6f, 4.6f)
            close()
        }
        if (filled) kiaFill(alpha = 0.25f, pathData = handset)
        kiaStroke(if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR, pathData = handset)
    }

    fun smartphone(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("smartphone_$filled") {
        if (filled) kiaFill(alpha = 0.2f) { roundRect(6.8f, 3.6f, 17.2f, 20.4f, 2.4f) }
        kiaStroke {
            roundRect(6.8f, 3.6f, 17.2f, 20.4f, 2.4f)
            moveTo(10.4f, 17.6f)
            lineTo(13.6f, 17.6f)
        }
    }

    fun projection(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("projection_$filled") {
        if (filled) kiaFill(alpha = 0.2f) { roundRect(3.8f, 5.2f, 20.2f, 16.0f, 2.4f) }
        kiaStroke(if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR) {
            roundRect(3.8f, 5.2f, 20.2f, 16.0f, 2.4f)
            moveTo(8.8f, 19.0f)
            lineTo(15.2f, 19.0f)
            moveTo(12f, 16.0f)
            lineTo(12f, 19.0f)
        }
        kiaStroke(AutoDeckKiaVectorSpec.STROKE_FINE) {
            // Subtle crisp cast/projection signal inside the display
            moveTo(7.4f, 13.2f)
            quadTo(10.0f, 13.2f, 10.0f, 10.6f)
            moveTo(7.4f, 10.2f)
            quadTo(12.8f, 10.2f, 12.8f, 15.6f)
        }
        kiaFill { circle(7.6f, 13.0f, 1.0f) }
        kiaStroke(AutoDeckKiaVectorSpec.STROKE_FINE) {
            roundRect(14.0f, 8.2f, 17.6f, 13.2f, 0.9f)
        }
    }

    fun usb(): ImageVector = AutoDeckKiaVectorSpec.build("usb") {
        kiaStroke {
            moveTo(12f, 17.0f)
            lineTo(12f, 5.2f)
            moveTo(9.4f, 7.6f)
            lineTo(12f, 4.8f)
            lineTo(14.6f, 7.6f)
            moveTo(12f, 14.4f)
            lineTo(7.6f, 11.8f)
            lineTo(7.6f, 9.6f)
            moveTo(12f, 12.6f)
            lineTo(16.4f, 10.0f)
            lineTo(16.4f, 8.4f)
        }
        kiaFill { circle(12f, 18.2f, 1.65f) }
        kiaFill { circle(7.6f, 9.0f, 1.25f) }
        kiaFill { roundRect(15.2f, 6.4f, 17.6f, 8.8f, 0.5f) }
    }

    fun mic(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("mic_$filled") {
        if (filled) kiaFill(alpha = 0.25f) { roundRect(9.1f, 4.2f, 14.9f, 12.4f, 2.9f) }
        kiaStroke(if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR) {
            roundRect(9.1f, 4.2f, 14.9f, 12.4f, 2.9f)
            arcToOval(6.4f, 5.6f, 17.6f, 16.0f, 180f, -180f, true)
            moveTo(12f, 16.0f)
            lineTo(12f, 19.6f)
            moveTo(8.8f, 19.6f)
            lineTo(15.2f, 19.6f)
        }
    }

    fun voiceWave(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("voice_wave_$filled") {
        if (filled) kiaFill(alpha = 0.18f) { circle(12f, 12f, 8.2f) }
        kiaStroke(if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR) {
            moveTo(5.2f, 13.8f)
            lineTo(5.2f, 10.2f)
            moveTo(8.6f, 16.8f)
            lineTo(8.6f, 7.2f)
            moveTo(12.0f, 19.2f)
            lineTo(12.0f, 4.8f)
            moveTo(15.4f, 16.2f)
            lineTo(15.4f, 7.8f)
            moveTo(18.8f, 13.6f)
            lineTo(18.8f, 10.4f)
        }
    }

    fun micOff(): ImageVector = AutoDeckKiaVectorSpec.build("mic_off") {
        kiaStroke {
            roundRect(9f, 4f, 15f, 12.6f, 3f)
            moveTo(6.2f, 10.8f)
            arcToOval(6.2f, 5.4f, 17.8f, 16.4f, 180f, -180f, false)
            moveTo(12f, 16.4f)
            lineTo(12f, 20f)
            moveTo(4.8f, 19.2f)
            lineTo(19.2f, 4.8f)
        }
    }

    fun play(filled: Boolean = true): ImageVector = AutoDeckKiaVectorSpec.build("play_$filled") {
        val tri: PathBuilder.() -> Unit = {
            moveTo(7.4f, 5.2f)
            lineTo(18.8f, 12f)
            lineTo(7.4f, 18.8f)
            close()
        }
        if (filled) kiaFill(alpha = 0.92f, pathData = tri)
        kiaStroke(AutoDeckKiaVectorSpec.STROKE_FINE, pathData = tri)
    }

    fun pause(filled: Boolean = true): ImageVector = AutoDeckKiaVectorSpec.build("pause_$filled") {
        if (filled) {
            kiaFill { roundRect(6.5f, 5.4f, 10.4f, 18.6f, 1.4f) }
            kiaFill { roundRect(13.6f, 5.4f, 17.5f, 18.6f, 1.4f) }
        } else {
            kiaStroke(AutoDeckKiaVectorSpec.STROKE_ACTIVE) {
                roundRect(6.8f, 5.4f, 10.3f, 18.6f, 1.4f)
                roundRect(13.7f, 5.4f, 17.2f, 18.6f, 1.4f)
            }
        }
    }

    fun stop(filled: Boolean = true): ImageVector = AutoDeckKiaVectorSpec.build("stop_$filled") {
        if (filled) {
            kiaFill { roundRect(6f, 6f, 18f, 18f, 2.2f) }
        } else {
            kiaStroke { roundRect(6f, 6f, 18f, 18f, 2.2f) }
        }
    }

    fun skipNext(): ImageVector = AutoDeckKiaVectorSpec.build("skip_next") {
        kiaFill {
            moveTo(6.2f, 6.2f)
            lineTo(14.8f, 12f)
            lineTo(6.2f, 17.8f)
            close()
        }
        kiaStroke(AutoDeckKiaVectorSpec.STROKE_ACTIVE) {
            moveTo(17.4f, 6.4f)
            lineTo(17.4f, 17.6f)
        }
    }

    fun skipPrevious(): ImageVector = AutoDeckKiaVectorSpec.build("skip_previous") {
        kiaFill {
            moveTo(17.8f, 6.2f)
            lineTo(9.2f, 12f)
            lineTo(17.8f, 17.8f)
            close()
        }
        kiaStroke(AutoDeckKiaVectorSpec.STROKE_ACTIVE) {
            moveTo(6.6f, 6.4f)
            lineTo(6.6f, 17.6f)
        }
    }

    fun fastForward(): ImageVector = AutoDeckKiaVectorSpec.build("fast_forward") {
        kiaStroke {
            moveTo(4.8f, 7f)
            lineTo(12f, 12f)
            lineTo(4.8f, 17f)
            close()
            moveTo(12.2f, 7f)
            lineTo(19.4f, 12f)
            lineTo(12.2f, 17f)
            close()
        }
    }

    fun fastRewind(): ImageVector = AutoDeckKiaVectorSpec.build("fast_rewind") {
        kiaStroke {
            moveTo(19.2f, 7f)
            lineTo(12f, 12f)
            lineTo(19.2f, 17f)
            close()
            moveTo(11.8f, 7f)
            lineTo(4.6f, 12f)
            lineTo(11.8f, 17f)
            close()
        }
    }

    fun musicNote(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("music_note_$filled") {
        kiaStroke(if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR) {
            moveTo(10.0f, 16.8f)
            lineTo(10.0f, 6.8f)
            quadTo(10.0f, 5.8f, 11.0f, 5.6f)
            lineTo(17.2f, 4.4f)
            quadTo(18.2f, 4.2f, 18.2f, 5.2f)
            lineTo(18.2f, 15.2f)
        }
        kiaStroke(AutoDeckKiaVectorSpec.STROKE_FINE) {
            moveTo(10.0f, 9.4f)
            lineTo(18.2f, 7.8f)
        }
        if (filled) {
            kiaFill { circle(7.7f, 16.9f, 2.4f) }
            kiaFill { circle(15.9f, 15.3f, 2.4f) }
        } else {
            kiaStroke {
                circle(7.7f, 16.9f, 2.3f)
                circle(15.9f, 15.3f, 2.3f)
            }
        }
    }

    fun radio(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("radio_$filled") {
        if (filled) kiaFill(alpha = 0.22f) { roundRect(3.8f, 8.6f, 20.2f, 18.8f, 2.6f) }
        kiaStroke(if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR) {
            roundRect(3.8f, 8.6f, 20.2f, 18.8f, 2.6f)
            moveTo(7.2f, 8.6f)
            lineTo(16.6f, 4.8f)
        }
        kiaStroke(AutoDeckKiaVectorSpec.STROKE_FINE) {
            circle(8.6f, 13.7f, 2.4f)
            moveTo(13.6f, 12.1f)
            lineTo(17.4f, 12.1f)
            moveTo(13.6f, 15.3f)
            lineTo(17.4f, 15.3f)
        }
    }

    fun video(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("video_$filled") {
        if (filled) kiaFill(alpha = 0.22f) { roundRect(3.8f, 6.4f, 16.2f, 17.6f, 2.4f) }
        kiaStroke(if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR) {
            roundRect(3.8f, 6.4f, 16.2f, 17.6f, 2.4f)
            moveTo(16.2f, 10.6f)
            lineTo(19.9f, 8.2f)
            quadTo(20.4f, 7.9f, 20.4f, 8.6f)
            lineTo(20.4f, 15.4f)
            quadTo(20.4f, 16.1f, 19.9f, 15.8f)
            lineTo(16.2f, 13.4f)
        }
    }

    fun equalizer(): ImageVector = AutoDeckKiaVectorSpec.build("equalizer") {
        kiaStroke(AutoDeckKiaVectorSpec.STROKE_ACTIVE) {
            moveTo(5.6f, 14.4f)
            lineTo(5.6f, 9.6f)
            moveTo(9.8f, 18.6f)
            lineTo(9.8f, 5.4f)
            moveTo(14.2f, 16.2f)
            lineTo(14.2f, 7.8f)
            moveTo(18.4f, 13.8f)
            lineTo(18.4f, 10.2f)
        }
    }

    fun volume(muted: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("volume_$muted") {
        kiaStroke {
            moveTo(4.4f, 9.6f)
            lineTo(7.8f, 9.6f)
            lineTo(12.0f, 6.0f)
            lineTo(12.0f, 18.0f)
            lineTo(7.8f, 14.4f)
            lineTo(4.4f, 14.4f)
            close()
        }
        if (muted) {
            kiaStroke(AutoDeckKiaVectorSpec.STROKE_ACTIVE) {
                moveTo(15.4f, 9.6f)
                lineTo(19.6f, 14.4f)
                moveTo(19.6f, 9.6f)
                lineTo(15.4f, 14.4f)
            }
        } else {
            kiaStroke(AutoDeckKiaVectorSpec.STROKE_FINE) {
                moveTo(15.2f, 9.2f)
                quadTo(17.2f, 12f, 15.2f, 14.8f)
                moveTo(17.8f, 7.0f)
                quadTo(20.6f, 12f, 17.8f, 17.0f)
            }
        }
    }

    fun speaker(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("speaker_$filled") {
        if (filled) kiaFill(alpha = 0.22f) { roundRect(6f, 3.8f, 18f, 20.2f, 2.4f) }
        kiaStroke {
            roundRect(6f, 3.8f, 18f, 20.2f, 2.4f)
            circle(12f, 14.4f, 3.3f)
        }
        kiaFill { circle(12f, 7.8f, 1.15f) }
    }

    fun bell(muted: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("bell_$muted") {
        val bellBody: PathBuilder.() -> Unit = {
            moveTo(6.2f, 16.0f)
            lineTo(17.8f, 16.0f)
            quadTo(16.6f, 14.4f, 16.6f, 10.6f)
            curveTo(16.6f, 7.4f, 14.6f, 5.2f, 12.0f, 5.2f)
            curveTo(9.4f, 5.2f, 7.4f, 7.4f, 7.4f, 10.6f)
            quadTo(7.4f, 14.4f, 6.2f, 16.0f)
            close()
        }
        if (!muted) {
            kiaStroke(pathData = bellBody)
        } else {
            kiaStroke(alpha = 0.92f, pathData = bellBody)
            kiaStroke(AutoDeckKiaVectorSpec.STROKE_ACTIVE) {
                moveTo(5.0f, 19.0f)
                lineTo(19.0f, 5.0f)
            }
        }
        kiaStroke(AutoDeckKiaVectorSpec.STROKE_FINE) {
            moveTo(10.0f, 18.6f)
            quadTo(12f, 20.2f, 14.0f, 18.6f)
        }
    }

    fun folder(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("folder_$filled") {
        val body: PathBuilder.() -> Unit = {
            moveTo(3.8f, 6.4f)
            lineTo(9.4f, 6.4f)
            lineTo(11.4f, 8.6f)
            lineTo(20.2f, 8.6f)
            lineTo(20.2f, 18.4f)
            lineTo(3.8f, 18.4f)
            close()
        }
        if (filled) kiaFill(alpha = 0.2f, pathData = body)
        kiaStroke(pathData = body)
    }

    fun battery(): ImageVector = AutoDeckKiaVectorSpec.build("battery") {
        kiaStroke {
            roundRect(3.6f, 7.6f, 18.6f, 16.4f, 2f)
            moveTo(20.6f, 10.4f)
            lineTo(20.6f, 13.6f)
        }
        kiaFill(alpha = 0.4f) { roundRect(5.8f, 9.8f, 13.4f, 14.2f, 1f) }
    }

    fun fuel(): ImageVector = AutoDeckKiaVectorSpec.build("fuel") {
        kiaStroke {
            roundRect(5f, 4.6f, 14f, 19.4f, 1.8f)
            moveTo(7.4f, 7.4f)
            lineTo(11.6f, 7.4f)
            lineTo(11.6f, 10.8f)
            lineTo(7.4f, 10.8f)
            close()
            moveTo(14f, 8.2f)
            lineTo(17.4f, 10.4f)
            lineTo(17.4f, 16.4f)
            arcToOval(15.6f, 14.6f, 19.2f, 18.2f, 0f, 180f, true)
            lineTo(15.6f, 13.0f)
            lineTo(14f, 13.0f)
        }
    }

    fun shuffle(active: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("shuffle_$active") {
        kiaStroke(if (active) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR) {
            moveTo(4.2f, 7.4f)
            lineTo(8.2f, 7.4f)
            lineTo(15.4f, 16.6f)
            lineTo(19.6f, 16.6f)
            moveTo(17.2f, 14.2f)
            lineTo(19.6f, 16.6f)
            lineTo(17.2f, 19f)
            moveTo(4.2f, 16.6f)
            lineTo(8.2f, 16.6f)
            lineTo(10.6f, 13.6f)
            moveTo(13.2f, 10.4f)
            lineTo(15.4f, 7.4f)
            lineTo(19.6f, 7.4f)
            moveTo(17.2f, 5f)
            lineTo(19.6f, 7.4f)
            lineTo(17.2f, 9.8f)
        }
    }

    fun repeat(active: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("repeat_$active") {
        kiaStroke(if (active) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR) {
            moveTo(5f, 11.4f)
            lineTo(5f, 9.4f)
            arcToOval(5f, 6.8f, 10.2f, 12f, 180f, 90f, false)
            lineTo(18.8f, 6.8f)
            moveTo(16.4f, 4.4f)
            lineTo(19f, 6.8f)
            lineTo(16.4f, 9.2f)
            moveTo(19f, 12.6f)
            lineTo(19f, 14.6f)
            arcToOval(13.8f, 12f, 19f, 17.2f, 0f, 90f, false)
            lineTo(5.2f, 17.2f)
            moveTo(7.6f, 14.8f)
            lineTo(5f, 17.2f)
            lineTo(7.6f, 19.6f)
        }
    }

    fun repeatOne(): ImageVector = AutoDeckKiaVectorSpec.build("repeat_one") {
        kiaStroke(AutoDeckKiaVectorSpec.STROKE_ACTIVE) {
            moveTo(5f, 11.4f)
            lineTo(5f, 9.4f)
            arcToOval(5f, 6.8f, 10.2f, 12f, 180f, 90f, false)
            lineTo(18.8f, 6.8f)
            moveTo(16.4f, 4.4f)
            lineTo(19f, 6.8f)
            lineTo(16.4f, 9.2f)
            moveTo(19f, 12.6f)
            lineTo(19f, 14.6f)
            arcToOval(13.8f, 12f, 19f, 17.2f, 0f, 90f, false)
            lineTo(5.2f, 17.2f)
            moveTo(7.6f, 14.8f)
            lineTo(5f, 17.2f)
            lineTo(7.6f, 19.6f)
        }
        kiaStroke(AutoDeckKiaVectorSpec.STROKE_FINE) {
            moveTo(12.2f, 9.6f)
            lineTo(12.2f, 14.6f)
            moveTo(10.8f, 10.6f)
            lineTo(12.2f, 9.6f)
        }
    }

    fun hotspot(active: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("hotspot_$active") {
        kiaStroke(if (active) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR) {
            arcToOval(4.2f, 4.2f, 19.8f, 19.8f, 135f, 270f, true)
            arcToOval(7.6f, 7.6f, 16.4f, 16.4f, 135f, 270f, true)
        }
        kiaFill { circle(12f, 12f, 1.75f) }
    }

    fun contacts(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("contacts_$filled") {
        if (filled) kiaFill(alpha = 0.22f) { roundRect(4.4f, 4.4f, 19.6f, 19.6f, 2.6f) }
        kiaStroke { roundRect(4.4f, 4.4f, 19.6f, 19.6f, 2.6f) }
        kiaStroke(AutoDeckKiaVectorSpec.STROKE_FINE) {
            circle(12f, 10f, 2.3f)
            moveTo(7.8f, 16.6f)
            quadTo(12f, 13.2f, 16.2f, 16.6f)
        }
    }

    fun dialpad(): ImageVector = AutoDeckKiaVectorSpec.build("dialpad") {
        val xs = listOf(7.4f, 12f, 16.6f)
        val ys = listOf(5.8f, 10.2f, 14.6f)
        for (y in ys) {
            for (x in xs) {
                kiaFill { circle(x, y, 1.25f) }
            }
        }
        kiaFill { circle(12f, 18.8f, 1.25f) }
    }

    fun callEnd(): ImageVector = AutoDeckKiaVectorSpec.build("call_end") {
        kiaStroke(AutoDeckKiaVectorSpec.STROKE_ACTIVE) {
            moveTo(3.8f, 14.4f)
            quadTo(12f, 8f, 20.2f, 14.4f)
            moveTo(6.2f, 15.8f)
            lineTo(8.8f, 13.4f)
            moveTo(17.8f, 15.8f)
            lineTo(15.2f, 13.4f)
        }
    }

    fun headphones(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("headphones_$filled") {
        if (filled) {
            kiaFill(alpha = 0.25f) {
                roundRect(4.6f, 12.2f, 8.2f, 18.6f, 1.8f)
                roundRect(15.8f, 12.2f, 19.4f, 18.6f, 1.8f)
            }
        }
        kiaStroke {
            moveTo(5.6f, 13.2f)
            lineTo(5.6f, 11.4f)
            arcToOval(5.6f, 4.8f, 18.4f, 18f, 180f, 180f, false)
            lineTo(18.4f, 13.2f)
            roundRect(4.6f, 12.2f, 8.2f, 18.6f, 1.8f)
            roundRect(15.8f, 12.2f, 19.4f, 18.6f, 1.8f)
        }
    }

    fun thermometer(): ImageVector = AutoDeckKiaVectorSpec.build("thermometer") {
        kiaStroke {
            moveTo(10f, 13.8f)
            lineTo(10f, 6.2f)
            arcToOval(10f, 4.2f, 14f, 8.2f, 180f, 180f, false)
            lineTo(14f, 13.8f)
            arcToOval(8.4f, 13.2f, 15.6f, 20.4f, -58f, 296f, false)
        }
        kiaFill { circle(12f, 16.8f, 1.7f) }
        kiaStroke(AutoDeckKiaVectorSpec.STROKE_FINE) {
            moveTo(12f, 10.6f)
            lineTo(12f, 15.6f)
        }
    }

    fun wind(): ImageVector = AutoDeckKiaVectorSpec.build("wind") {
        kiaStroke {
            moveTo(4f, 9f)
            lineTo(15.6f, 9f)
            arcToOval(13.8f, 5.2f, 17.6f, 9f, 90f, -240f, false)
            moveTo(4f, 13f)
            lineTo(18.2f, 13f)
            arcToOval(16.4f, 13f, 20.2f, 16.8f, -90f, 240f, false)
            moveTo(4f, 17f)
            lineTo(11.6f, 17f)
        }
    }

    fun sun(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("sun_$filled") {
        if (filled) kiaFill(alpha = 0.25f) { circle(12f, 12f, 4.2f) }
        kiaStroke {
            circle(12f, 12f, 4.2f)
            moveTo(12f, 3.6f)
            lineTo(12f, 5.6f)
            moveTo(12f, 18.4f)
            lineTo(12f, 20.4f)
            moveTo(3.6f, 12f)
            lineTo(5.6f, 12f)
            moveTo(18.4f, 12f)
            lineTo(20.4f, 12f)
            moveTo(6.1f, 6.1f)
            lineTo(7.5f, 7.5f)
            moveTo(16.5f, 16.5f)
            lineTo(17.9f, 17.9f)
            moveTo(17.9f, 6.1f)
            lineTo(16.5f, 7.5f)
            moveTo(7.5f, 16.5f)
            lineTo(6.1f, 17.9f)
        }
    }

    fun moon(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("moon_$filled") {
        // Exact geometric crescent (two smooth Bézier arcs joining cleanly at top and bottom-right)
        val crescent: PathBuilder.() -> Unit = {
            moveTo(14.5f, 4.5f)
            curveTo(11.6f, 5.2f, 9.6f, 7.8f, 9.6f, 10.9f)
            curveTo(9.6f, 14.5f, 12.5f, 17.4f, 16.1f, 17.4f)
            curveTo(17.3f, 17.4f, 18.4f, 17.1f, 19.4f, 16.5f)
            curveTo(18.2f, 18.7f, 15.8f, 20.1f, 13.0f, 20.1f)
            curveTo(8.5f, 20.1f, 4.9f, 16.5f, 4.9f, 12.0f)
            curveTo(4.9f, 7.8f, 8.2f, 4.3f, 12.4f, 4.1f)
            curveTo(13.1f, 4.1f, 13.8f, 4.2f, 14.5f, 4.5f)
            close()
        }
        if (filled) kiaFill(alpha = 0.24f, pathData = crescent)
        kiaStroke(if (filled) AutoDeckKiaVectorSpec.STROKE_ACTIVE else AutoDeckKiaVectorSpec.STROKE_REGULAR, pathData = crescent)
    }

    fun disc(filled: Boolean = false): ImageVector = AutoDeckKiaVectorSpec.build("disc_$filled") {
        if (filled) kiaFill(alpha = 0.18f) { circle(12f, 12f, 8.2f) }
        kiaStroke {
            circle(12f, 12f, 8.2f)
            circle(12f, 12f, 2.4f)
        }
    }

    fun storage(): ImageVector = AutoDeckKiaVectorSpec.build("storage") {
        kiaStroke {
            roundRect(4.4f, 5f, 19.6f, 11f, 2f)
            roundRect(4.4f, 13f, 19.6f, 19f, 2f)
        }
        kiaFill { circle(8f, 8f, 0.9f) }
        kiaFill { circle(8f, 16f, 0.9f) }
    }

    fun link(): ImageVector = AutoDeckKiaVectorSpec.build("link") {
        kiaStroke {
            moveTo(9.8f, 14.2f)
            lineTo(14.2f, 9.8f)
            moveTo(10.8f, 8.4f)
            lineTo(12.2f, 7.0f)
            curveTo(13.8f, 5.4f, 16.4f, 5.4f, 18.0f, 7.0f)
            curveTo(19.6f, 8.6f, 19.6f, 11.2f, 18.0f, 12.8f)
            lineTo(16.6f, 14.2f)
            moveTo(13.2f, 15.6f)
            lineTo(11.8f, 17.0f)
            curveTo(10.2f, 18.6f, 7.6f, 18.6f, 6.0f, 17.0f)
            curveTo(4.4f, 15.4f, 4.4f, 12.8f, 6.0f, 11.2f)
            lineTo(7.4f, 9.8f)
        }
    }

    fun airRecirculate(): ImageVector = AutoDeckKiaVectorSpec.build("air_recirculate") {
        kiaStroke {
            arcToOval(5.2f, 5.2f, 18.8f, 18.8f, 190f, 155f, true)
            moveTo(15.8f, 8.2f)
            lineTo(18.6f, 10.6f)
            lineTo(19.8f, 7.0f)
            arcToOval(5.2f, 5.2f, 18.8f, 18.8f, 15f, 150f, true)
            moveTo(8.2f, 15.8f)
            lineTo(5.4f, 13.4f)
            lineTo(4.2f, 17.0f)
        }
    }
}
