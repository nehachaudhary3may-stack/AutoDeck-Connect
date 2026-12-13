package com.example.music

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * Reliably detects whether AutoDeck is running inside an Android emulator environment
 * (such as the Google AI Studio streaming Android emulator or AVD) versus a physical
 * Android head unit / phone.
 *
 * Demo USB Testing Mode is ONLY surfaced on emulator environments so physical Android 9
 * head units always rely directly on real USB pen-drive storage APIs.
 */
object EmulatorEnvironmentDetector {

    fun isRunningOnEmulator(): Boolean = isEmulatorBuild(
        fingerprint = Build.FINGERPRINT.orEmpty(),
        model = Build.MODEL.orEmpty(),
        manufacturer = Build.MANUFACTURER.orEmpty(),
        brand = Build.BRAND.orEmpty(),
        device = Build.DEVICE.orEmpty(),
        product = Build.PRODUCT.orEmpty(),
        hardware = Build.HARDWARE.orEmpty()
    )

    fun isEmulatorBuild(
        fingerprint: String,
        model: String,
        manufacturer: String,
        brand: String,
        device: String,
        product: String,
        hardware: String
    ): Boolean {
        val fp = fingerprint.lowercase(Locale.US)
        val mdl = model.lowercase(Locale.US)
        val mfg = manufacturer.lowercase(Locale.US)
        val br = brand.lowercase(Locale.US)
        val dev = device.lowercase(Locale.US)
        val prod = product.lowercase(Locale.US)
        val hw = hardware.lowercase(Locale.US)

        return fp.startsWith("generic") ||
            fp.startsWith("unknown") ||
            fp.contains("emulator") ||
            fp.contains("sdk_gphone") ||
            fp.contains("vsoc") ||
            fp.contains("cuttlefish") ||
            fp.contains("aosp_cf_") ||
            (fp.contains("test-keys") && (prod.contains("sdk") || prod.contains("cf_") || hw.contains("ranchu") || hw.contains("goldfish") || hw.contains("cutf"))) ||
            mdl.contains("google_sdk") ||
            mdl.contains("emulator") ||
            mdl.contains("android sdk built for") ||
            mdl.contains("sdk_gphone") ||
            mdl.contains("cuttlefish") ||
            mfg.contains("genymotion") ||
            hw.contains("goldfish") ||
            hw.contains("ranchu") ||
            hw.contains("cutf") ||
            hw.contains("vsoc") ||
            hw.contains("vbox86") ||
            prod.contains("sdk_google") ||
            prod.contains("google_sdk") ||
            prod.contains("sdk_gphone") ||
            prod.contains("sdk_x86") ||
            prod.contains("emulator") ||
            prod.contains("simulator") ||
            prod.contains("vbox86p") ||
            prod.contains("aosp_cf_") ||
            prod.contains("cf_x86") ||
            prod.contains("cf_arm") ||
            prod.contains("vsoc") ||
            (br.startsWith("generic") && dev.startsWith("generic")) ||
            dev.startsWith("emu64") ||
            dev.startsWith("generic_x86") ||
            dev.contains("vsoc") ||
            dev.contains("cuttlefish") ||
            fp == "robolectric" ||
            hw == "robolectric"
    }
}

/**
 * Emulator-only Demo Music Library providing realistic sample tracks with custom artwork
 * and real synthesized PCM `.wav` audio files so every ExoPlayer control (Play/Pause,
 * Next/Previous, Shuffle/Repeat, Seek Bar, Mini Player, Background Service, Advanced Sound
 * Studio EQ, Recently Played, and Favourites) can be tested end-to-end when no physical USB
 * pen drive can be mounted in the cloud Android emulator.
 *
 * All demo tracks carry [MusicSourceOrigin.DEMO_TEST] and the `autodeck-demo://` URI scheme
 * so they are unmistakably labelled and can never be confused with real USB storage files.
 */
object DemoMusicCatalog {

    const val DEMO_URI_PREFIX = "autodeck-demo://track/"
    private const val DEMO_CACHE_DIR = "autodeck_demo_audio"
    private const val SAMPLE_RATE_HZ = 16_000
    private const val CHANNELS = 1
    private const val BITS_PER_SAMPLE = 16
    private const val LOOP_SECONDS = 4

    private data class DemoTrackSpec(
        val id: String,
        val title: String,
        val artist: String,
        val album: String,
        val folderKey: String,
        val folderName: String,
        val durationMs: Long,
        val trackNumber: Int,
        val gradientStart: Int,
        val gradientEnd: Int,
        val accentColor: Int,
        /** Four chords (Hz triads) cycled across the 4-second synthesized synth loop. */
        val chordProgressionHz: List<DoubleArray>
    )

    private val specs: List<DemoTrackSpec> = listOf(
        DemoTrackSpec(
            id = "midnight_highway",
            title = "Midnight Highway",
            artist = "Aria Verma",
            album = "Neon Horizons",
            folderKey = "demo_folder_highway",
            folderName = "Demo • Highway Cruise",
            durationMs = 222_000L, // 3:42
            trackNumber = 1,
            gradientStart = Color.parseColor("#1D1148"),
            gradientEnd = Color.parseColor("#6D28D9"),
            accentColor = Color.parseColor("#38BDF8"),
            chordProgressionHz = listOf(
                doubleArrayOf(261.63, 329.63, 392.00), // C
                doubleArrayOf(196.00, 246.94, 293.66), // G
                doubleArrayOf(220.00, 261.63, 329.63), // Am
                doubleArrayOf(174.61, 220.00, 261.63)  // F
            )
        ),
        DemoTrackSpec(
            id = "velvet_rain",
            title = "Velvet Rain",
            artist = "Rohan Kapoor",
            album = "Monsoon Sessions",
            folderKey = "demo_folder_city",
            folderName = "Demo • City Nights",
            durationMs = 255_000L, // 4:15
            trackNumber = 2,
            gradientStart = Color.parseColor("#0F2027"),
            gradientEnd = Color.parseColor("#2C5364"),
            accentColor = Color.parseColor("#5EEAD4"),
            chordProgressionHz = listOf(
                doubleArrayOf(220.00, 261.63, 329.63), // Am
                doubleArrayOf(174.61, 220.00, 261.63), // F
                doubleArrayOf(261.63, 329.63, 392.00), // C
                doubleArrayOf(196.00, 246.94, 293.66)  // G
            )
        ),
        DemoTrackSpec(
            id = "golden_coastline",
            title = "Golden Coastline",
            artist = "Elena Cruz",
            album = "Pacific Drive",
            folderKey = "demo_folder_highway",
            folderName = "Demo • Highway Cruise",
            durationMs = 208_000L, // 3:28
            trackNumber = 3,
            gradientStart = Color.parseColor("#7C2D12"),
            gradientEnd = Color.parseColor("#EA580C"),
            accentColor = Color.parseColor("#FDE047"),
            chordProgressionHz = listOf(
                doubleArrayOf(174.61, 220.00, 261.63), // F
                doubleArrayOf(196.00, 246.94, 293.66), // G
                doubleArrayOf(220.00, 261.63, 329.63), // Am
                doubleArrayOf(261.63, 329.63, 392.00)  // C
            )
        ),
        DemoTrackSpec(
            id = "skyline_echoes",
            title = "Skyline Echoes",
            artist = "Rohan Kapoor",
            album = "City After Dark",
            folderKey = "demo_folder_city",
            folderName = "Demo • City Nights",
            durationMs = 245_000L, // 4:05
            trackNumber = 4,
            gradientStart = Color.parseColor("#3B0764"),
            gradientEnd = Color.parseColor("#BE185D"),
            accentColor = Color.parseColor("#F9A8D4"),
            chordProgressionHz = listOf(
                doubleArrayOf(293.66, 349.23, 440.00), // Dm
                doubleArrayOf(233.08, 293.66, 349.23), // Bb
                doubleArrayOf(261.63, 329.63, 392.00), // C
                doubleArrayOf(220.00, 277.18, 329.63)  // A
            )
        ),
        DemoTrackSpec(
            id = "acoustic_horizon",
            title = "Acoustic Horizon",
            artist = "Kabir Sen",
            album = "Unplugged Roads",
            folderKey = "demo_folder_acoustic",
            folderName = "Demo • Acoustic Drive",
            durationMs = 234_000L, // 3:54
            trackNumber = 5,
            gradientStart = Color.parseColor("#14532D"),
            gradientEnd = Color.parseColor("#0D9488"),
            accentColor = Color.parseColor("#A7F3D0"),
            chordProgressionHz = listOf(
                doubleArrayOf(196.00, 246.94, 293.66), // G
                doubleArrayOf(293.66, 369.99, 440.00), // D
                doubleArrayOf(164.81, 196.00, 246.94), // Em
                doubleArrayOf(261.63, 329.63, 392.00)  // C
            )
        ),
        DemoTrackSpec(
            id = "starlight_overdrive",
            title = "Starlight Overdrive",
            artist = "Aria Verma",
            album = "Neon Horizons",
            folderKey = "demo_folder_highway",
            folderName = "Demo • Highway Cruise",
            durationMs = 271_000L, // 4:31
            trackNumber = 6,
            gradientStart = Color.parseColor("#1E1B4B"),
            gradientEnd = Color.parseColor("#2563EB"),
            accentColor = Color.parseColor("#93C5FD"),
            chordProgressionHz = listOf(
                doubleArrayOf(164.81, 196.00, 246.94), // Em
                doubleArrayOf(261.63, 329.63, 392.00), // C
                doubleArrayOf(196.00, 246.94, 293.66), // G
                doubleArrayOf(293.66, 369.99, 440.00)  // D
            )
        )
    )

    private val artworkCache = LruCache<String, Bitmap>(12)

    val demoTracks: List<UsbAudioTrack> by lazy {
        specs.map { spec ->
            UsbAudioTrack(
                uriString = "$DEMO_URI_PREFIX${spec.id}",
                title = spec.title,
                artist = spec.artist,
                album = spec.album,
                displayName = "${spec.title} (Demo).wav",
                folderKey = spec.folderKey,
                folderName = spec.folderName,
                rootTreeUri = null,
                origin = MusicSourceOrigin.DEMO_TEST,
                mimeType = "audio/wav",
                durationMs = spec.durationMs,
                sizeBytes = ((spec.durationMs / 1000L) * SAMPLE_RATE_HZ * 2L) + 44L,
                trackNumber = spec.trackNumber
            )
        }
    }

    fun isDemoUri(uriString: String): Boolean = uriString.startsWith(DEMO_URI_PREFIX)

    fun getOrCreateDemoArtwork(uriString: String): Bitmap? {
        if (!isDemoUri(uriString)) return null
        artworkCache.get(uriString)?.let { return it }
        val id = uriString.removePrefix(DEMO_URI_PREFIX)
        val spec = specs.firstOrNull { it.id == id } ?: return null
        val bitmap = renderDemoArtworkBitmap(spec)
        artworkCache.put(uriString, bitmap)
        return bitmap
    }

    /**
     * Synthesizes a real, standard RIFF PCM 16-bit WAV file in app-private cache matching the
     * demo track's realistic duration so Media3 ExoPlayer plays real audio with full seeking,
     * background playback, and real audio-session DSP routing.
     */
    suspend fun ensurePlayableDemoFile(context: Context, track: UsbAudioTrack): File =
        withContext(Dispatchers.IO) {
            val id = track.uriString.removePrefix(DEMO_URI_PREFIX).ifBlank { "sample" }
            val spec = specs.firstOrNull { it.id == id } ?: specs.first()
            val dir = File(context.applicationContext.cacheDir, DEMO_CACHE_DIR).apply { mkdirs() }
            val outFile = File(dir, "$id.wav")

            val durationSec = (track.durationMs / 1000L).coerceIn(12L, 300L).toInt()
            val totalSamples = durationSec * SAMPLE_RATE_HZ
            val totalDataBytes = totalSamples * CHANNELS * (BITS_PER_SAMPLE / 8)
            val expectedFileSize = totalDataBytes.toLong() + 44L

            if (outFile.exists() && outFile.length() == expectedFileSize) {
                return@withContext outFile
            }

            val loopBytes = synthesizeChordLoopPcm(spec)
            val tmpFile = File(dir, "$id.wav.tmp")
            BufferedOutputStream(FileOutputStream(tmpFile), 32 * 1024).use { bos ->
                bos.write(buildWavHeader(totalDataBytes))
                var remaining = totalDataBytes
                while (remaining > 0) {
                    val toWrite = min(remaining, loopBytes.size)
                    bos.write(loopBytes, 0, toWrite)
                    remaining -= toWrite
                }
            }
            if (!tmpFile.renameTo(outFile)) {
                tmpFile.copyTo(outFile, overwrite = true)
                tmpFile.delete()
            }
            outFile
        }

    fun clearDemoAudioCache(context: Context) {
        runCatching {
            val dir = File(context.applicationContext.cacheDir, DEMO_CACHE_DIR)
            if (dir.exists()) {
                dir.listFiles()?.forEach { it.delete() }
            }
        }
    }

    private fun synthesizeChordLoopPcm(spec: DemoTrackSpec): ByteArray {
        val totalLoopSamples = SAMPLE_RATE_HZ * LOOP_SECONDS
        val samplesPerChord = SAMPLE_RATE_HZ
        val buffer = ByteBuffer.allocate(totalLoopSamples * 2).order(ByteOrder.LITTLE_ENDIAN)

        for (i in 0 until totalLoopSamples) {
            val chordIdx = (i / samplesPerChord) % spec.chordProgressionHz.size
            val posInChord = (i % samplesPerChord).toDouble() / samplesPerChord.toDouble()
            val chord = spec.chordProgressionHz[chordIdx]

            // Smooth attack and gentle exponential-like release so chords blend warmly with no clicks
            val attack = min(1.0, posInChord / 0.04)
            val release = min(1.0, (1.0 - posInChord) / 0.12)
            val decay = 0.55 + 0.45 * (1.0 - posInChord)
            val envelope = attack * release * decay

            val t = i.toDouble() / SAMPLE_RATE_HZ.toDouble()
            var mix = 0.0
            for (freq in chord) {
                // Fundamental + subtle warm second harmonic
                mix += 0.78 * sin(2.0 * PI * freq * t)
                mix += 0.22 * sin(2.0 * PI * (freq * 2.0) * t)
            }
            // Add subtle bass octave anchor
            mix += 0.35 * sin(2.0 * PI * (chord[0] * 0.5) * t)

            val normalized = (mix / (chord.size + 0.5)) * envelope * 0.32
            val pcmSample = (normalized * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
            buffer.putShort(pcmSample)
        }
        return buffer.array()
    }

    private fun buildWavHeader(dataBytes: Int): ByteArray {
        val byteRate = SAMPLE_RATE_HZ * CHANNELS * (BITS_PER_SAMPLE / 8)
        val blockAlign = (CHANNELS * (BITS_PER_SAMPLE / 8)).toShort()
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(36 + dataBytes)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16) // PCM chunk size
        header.putShort(1) // PCM format
        header.putShort(CHANNELS.toShort())
        header.putInt(SAMPLE_RATE_HZ)
        header.putInt(byteRate)
        header.putShort(blockAlign)
        header.putShort(BITS_PER_SAMPLE.toShort())
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(dataBytes)
        return header.array()
    }

    private fun renderDemoArtworkBitmap(spec: DemoTrackSpec): Bitmap {
        val size = 320
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        // Rich automotive gradient cover background
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, size.toFloat(), size.toFloat(),
                spec.gradientStart, spec.gradientEnd,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), bgPaint)

        // Stylized vinyl / cockpit horizon rings
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = spec.accentColor
            alpha = 95
            strokeWidth = 3f
        }
        canvas.drawCircle(size * 0.5f, size * 0.44f, size * 0.31f, ringPaint)
        ringPaint.alpha = 55
        canvas.drawCircle(size * 0.5f, size * 0.44f, size * 0.22f, ringPaint)

        // Stylized equalizer bars emblem
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = spec.accentColor
            alpha = 215
        }
        val heights = floatArrayOf(0.10f, 0.20f, 0.30f, 0.16f, 0.25f)
        val barWidth = 14f
        val gap = 10f
        val totalW = heights.size * barWidth + (heights.size - 1) * gap
        val startX = (size - totalW) / 2f
        val baseY = size * 0.57f
        heights.forEachIndexed { idx, frac ->
            val left = startX + idx * (barWidth + gap)
            val h = size * frac
            canvas.drawRoundRect(
                RectF(left, baseY - h, left + barWidth, baseY),
                7f, 7f, barPaint
            )
        }

        // Album title label at bottom
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(spec.album.take(18), size * 0.5f, size * 0.80f, titlePaint)

        val artistPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, 255, 255, 255)
            textSize = 16f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(spec.artist.take(22), size * 0.5f, size * 0.89f, artistPaint)

        // Unmistakable DEMO badge in top-right corner
        val badgeRect = RectF(size - 96f, 14f, size - 14f, 44f)
        val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(200, 15, 23, 42)
        }
        canvas.drawRoundRect(badgeRect, 10f, 10f, badgeBg)
        val badgeText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = spec.accentColor
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("DEMO", badgeRect.centerX(), badgeRect.centerY() + 5.5f, badgeText)

        return bmp
    }
}
