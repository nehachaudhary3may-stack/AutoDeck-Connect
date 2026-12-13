package com.example.startup

import android.content.Context
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import com.example.R
import java.io.File

/**
 * Describes a concrete video/audio stream profile so compatibility can be checked
 * accurately against actual Android MediaCodec decoder capabilities (not just resolution).
 */
data class VideoTrackSpec(
    val mimeType: String,
    val width: Int,
    val height: Int,
    val frameRate: Double,
    val avcProfile: Int? = null,
    val avcLevel: Int? = null,
    val audioMimeType: String? = MediaFormat.MIMETYPE_AUDIO_AAC
)

/**
 * A prioritized, playable welcome video candidate resolved for the current device.
 */
data class PlayableVideoCandidate(
    val uri: Uri,
    val displayName: String,
    val resolutionLabel: String,
    val tierKey: String,
    val durationMs: Long = 0L
)

/**
 * Abstraction over Android device codec and display capabilities so selection logic
 * can be verified both at runtime on real car head units and in JVM unit tests.
 */
interface DeviceVideoCapabilities {
    fun supportsVideo(spec: VideoTrackSpec, requireHardware: Boolean = false): Boolean
    fun supportsAudio(mimeType: String): Boolean
    fun maxDisplayLongEdgePx(): Int
}

/**
 * Real Android MediaCodecList + DisplayMetrics capability inspector.
 * Inspects actual hardware and software decoders, supported MIME types,
 * resolution + frame rate combinations, and H.264 profile/level constraints.
 */
class MediaCodecDeviceCapabilities(context: Context) : DeviceVideoCapabilities {

    private val appContext = context.applicationContext

    private val decoders: List<MediaCodecInfo> by lazy {
        runCatching {
            MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
                .filter { !it.isEncoder }
        }.getOrDefault(emptyList())
    }

    override fun supportsVideo(spec: VideoTrackSpec, requireHardware: Boolean): Boolean {
        if (spec.width <= 0 || spec.height <= 0 || spec.mimeType.isBlank()) return false

        return decoders.any { info ->
            if (requireHardware && !isHardwareAccelerated(info)) return@any false
            val matchesMime = info.supportedTypes.any { it.equals(spec.mimeType, ignoreCase = true) }
            if (!matchesMime) return@any false

            val caps = runCatching { info.getCapabilitiesForType(spec.mimeType) }.getOrNull()
                ?: return@any false
            val videoCaps = caps.videoCapabilities ?: return@any false

            val sizeAndRateOk = if (spec.frameRate > 0.0) {
                runCatching {
                    videoCaps.areSizeAndRateSupported(spec.width, spec.height, spec.frameRate)
                }.getOrDefault(false)
            } else {
                runCatching {
                    videoCaps.isSizeSupported(spec.width, spec.height)
                }.getOrDefault(false)
            }
            if (!sizeAndRateOk) return@any false

            if (spec.mimeType.equals(MediaFormat.MIMETYPE_VIDEO_AVC, ignoreCase = true) &&
                spec.avcProfile != null && spec.avcLevel != null
            ) {
                supportsAvcProfileAndLevel(caps.profileLevels, spec.avcProfile, spec.avcLevel)
            } else {
                true
            }
        }
    }

    override fun supportsAudio(mimeType: String): Boolean {
        if (mimeType.isBlank()) return true
        return decoders.any { info ->
            info.supportedTypes.any { it.equals(mimeType, ignoreCase = true) }
        }
    }

    override fun maxDisplayLongEdgePx(): Int {
        val dm = appContext.resources.displayMetrics
        return maxOf(dm.widthPixels, dm.heightPixels)
    }

    private fun isHardwareAccelerated(info: MediaCodecInfo): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            info.isHardwareAccelerated
        } else {
            val lower = info.name.lowercase()
            !lower.startsWith("omx.google.") &&
                !lower.startsWith("c2.android.") &&
                !lower.contains(".sw.") &&
                !lower.contains("software")
        }
    }

    companion object {
        /**
         * H.264 decoders supporting High profile can also decode Main and Baseline streams
         * at the same or lower level; Main decoders can also decode Baseline streams.
         */
        fun supportsAvcProfileAndLevel(
            profileLevels: Array<MediaCodecInfo.CodecProfileLevel>?,
            requiredProfile: Int,
            requiredLevel: Int
        ): Boolean {
            if (profileLevels.isNullOrEmpty()) return true
            val requiredRank = avcProfileRank(requiredProfile)
            return profileLevels.any { pl ->
                avcProfileRank(pl.profile) >= requiredRank && pl.level >= requiredLevel
            }
        }

        private fun avcProfileRank(profile: Int): Int = when (profile) {
            MediaCodecInfo.CodecProfileLevel.AVCProfileBaseline,
            MediaCodecInfo.CodecProfileLevel.AVCProfileConstrainedBaseline -> 1
            MediaCodecInfo.CodecProfileLevel.AVCProfileMain -> 2
            MediaCodecInfo.CodecProfileLevel.AVCProfileExtended -> 2
            MediaCodecInfo.CodecProfileLevel.AVCProfileHigh,
            MediaCodecInfo.CodecProfileLevel.AVCProfileConstrainedHigh -> 3
            MediaCodecInfo.CodecProfileLevel.AVCProfileHigh10,
            MediaCodecInfo.CodecProfileLevel.AVCProfileHigh422,
            MediaCodecInfo.CodecProfileLevel.AVCProfileHigh444 -> 4
            else -> 1
        }
    }
}

/**
 * Inspects actual video files and bundled welcome video tiers against device codec
 * capabilities to choose the highest compatible quality without unnecessary downscaling.
 */
object WelcomeVideoCompatibilitySelector {

    const val TIER_BUNDLED_4K = "bundled_4k_h264_high_l51"
    const val TIER_BUNDLED_1080P = "bundled_1080p_h264_main_l40"
    const val TIER_BUNDLED_720P = "bundled_720p_h264_baseline_l31"

    val SPEC_BUNDLED_4K = VideoTrackSpec(
        mimeType = MediaFormat.MIMETYPE_VIDEO_AVC,
        width = 3840,
        height = 2160,
        frameRate = 60.0,
        avcProfile = MediaCodecInfo.CodecProfileLevel.AVCProfileHigh,
        avcLevel = MediaCodecInfo.CodecProfileLevel.AVCLevel51,
        audioMimeType = MediaFormat.MIMETYPE_AUDIO_AAC
    )

    val SPEC_BUNDLED_1080P = VideoTrackSpec(
        mimeType = MediaFormat.MIMETYPE_VIDEO_AVC,
        width = 1920,
        height = 1080,
        frameRate = 30.0,
        avcProfile = MediaCodecInfo.CodecProfileLevel.AVCProfileMain,
        avcLevel = MediaCodecInfo.CodecProfileLevel.AVCLevel4,
        audioMimeType = MediaFormat.MIMETYPE_AUDIO_AAC
    )

    val SPEC_BUNDLED_720P = VideoTrackSpec(
        mimeType = MediaFormat.MIMETYPE_VIDEO_AVC,
        width = 1280,
        height = 720,
        frameRate = 30.0,
        avcProfile = MediaCodecInfo.CodecProfileLevel.AVCProfileBaseline,
        avcLevel = MediaCodecInfo.CodecProfileLevel.AVCLevel31,
        audioMimeType = MediaFormat.MIMETYPE_AUDIO_AAC
    )

    data class BundledTierDescriptor(
        val tierKey: String,
        val rawResId: Int,
        val resolutionLabel: String,
        val spec: VideoTrackSpec,
        val requireHardware: Boolean,
        val minDisplayLongEdgeForPrimaryPx: Int = 0
    )

    fun defaultBundledTiers(): List<BundledTierDescriptor> = listOf(
        BundledTierDescriptor(
            tierKey = TIER_BUNDLED_4K,
            rawResId = R.raw.default_welcome_video,
            resolutionLabel = "3840×2160",
            spec = SPEC_BUNDLED_4K,
            requireHardware = true,
            minDisplayLongEdgeForPrimaryPx = 2160
        ),
        BundledTierDescriptor(
            tierKey = TIER_BUNDLED_1080P,
            rawResId = R.raw.default_welcome_video_1080p,
            resolutionLabel = "1920×1080",
            spec = SPEC_BUNDLED_1080P,
            requireHardware = false
        ),
        BundledTierDescriptor(
            tierKey = TIER_BUNDLED_720P,
            rawResId = R.raw.default_welcome_video_720p,
            resolutionLabel = "1280×720",
            spec = SPEC_BUNDLED_720P,
            requireHardware = false
        )
    )

    /**
     * Pure tier selection algorithm: selects all compatible bundled tiers ordered from
     * highest compatible quality downward, skipping any tier already proven incompatible
     * on this head unit.
     */
    fun selectCompatibleBundledTiers(
        capabilities: DeviceVideoCapabilities,
        failedTierKeys: Set<String> = emptySet(),
        tiers: List<BundledTierDescriptor> = defaultBundledTiers()
    ): List<BundledTierDescriptor> {
        val displayLongEdge = capabilities.maxDisplayLongEdgePx()
        val compatible = mutableListOf<BundledTierDescriptor>()

        for (tier in tiers) {
            if (tier.tierKey in failedTierKeys) continue
            if (tier.minDisplayLongEdgeForPrimaryPx > 0 &&
                displayLongEdge in 1 until tier.minDisplayLongEdgeForPrimaryPx
            ) {
                // Display cannot benefit from 4K UHD over 1080p Full HD; avoid 4K60 decoder pressure
                // on 720p/1080p car head units while preserving crisp native 1080p quality.
                continue
            }
            val audioOk = tier.spec.audioMimeType == null || capabilities.supportsAudio(tier.spec.audioMimeType)
            if (audioOk && capabilities.supportsVideo(tier.spec, requireHardware = tier.requireHardware)) {
                compatible.add(tier)
            }
        }

        // If the device's MediaCodecList reported incomplete capabilities, still offer the
        // universal 720p H.264 Baseline L3.1 rendition unless it already failed on this device.
        if (compatible.isEmpty()) {
            val universalFallback = tiers.lastOrNull { it.tierKey !in failedTierKeys }
            if (universalFallback != null) {
                compatible.add(universalFallback)
            }
        }

        return compatible
    }

    /**
     * Resolves playable URIs for the compatible bundled tiers on this device.
     */
    fun resolveBundledCandidates(
        context: Context,
        displayName: String,
        capabilities: DeviceVideoCapabilities,
        failedTierKeys: Set<String> = emptySet()
    ): List<PlayableVideoCandidate> {
        val selectedTiers = selectCompatibleBundledTiers(
            capabilities = capabilities,
            failedTierKeys = failedTierKeys
        )

        return selectedTiers.mapNotNull { tier ->
            val available = runCatching {
                context.resources.openRawResourceFd(tier.rawResId).use { it.length > 0L }
            }.getOrDefault(false)
            if (!available) return@mapNotNull null

            PlayableVideoCandidate(
                uri = Uri.parse("android.resource://${context.packageName}/${tier.rawResId}"),
                displayName = displayName,
                resolutionLabel = tier.resolutionLabel,
                tierKey = tier.tierKey,
                durationMs = 10_860L
            )
        }
    }

    /**
     * Inspects an on-device MP4 file's actual codec, resolution, frame rate, profile,
     * and level using MediaExtractor + MediaMetadataRetriever.
     */
    fun inspectVideoFileSpec(file: File): Pair<VideoTrackSpec, Long>? {
        if (!file.exists() || !file.canRead() || file.length() <= 0L) return null

        val extractor = MediaExtractor()
        val retriever = MediaMetadataRetriever()
        return try {
            extractor.setDataSource(file.absolutePath)
            var videoMime: String? = null
            var width = 0
            var height = 0
            var frameRate = 0.0
            var avcProfile: Int? = null
            var avcLevel: Int? = null
            var audioMime: String? = null
            var durationMs = 0L

            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("video/") && videoMime == null) {
                    videoMime = mime
                    width = format.getIntegerOrZero(MediaFormat.KEY_WIDTH)
                    height = format.getIntegerOrZero(MediaFormat.KEY_HEIGHT)
                    frameRate = format.getFrameRateOrZero()
                    if (format.containsKey(MediaFormat.KEY_PROFILE)) {
                        avcProfile = runCatching { format.getInteger(MediaFormat.KEY_PROFILE) }.getOrNull()
                    }
                    if (format.containsKey(MediaFormat.KEY_LEVEL)) {
                        avcLevel = runCatching { format.getInteger(MediaFormat.KEY_LEVEL) }.getOrNull()
                    }
                    if (format.containsKey(MediaFormat.KEY_DURATION)) {
                        val us = runCatching { format.getLong(MediaFormat.KEY_DURATION) }.getOrDefault(0L)
                        if (us > 0L) durationMs = us / 1000L
                    }
                } else if (mime.startsWith("audio/") && audioMime == null) {
                    audioMime = mime
                }
            }

            // Fill any missing metadata (e.g., duration, dimensions, capture/frame rate) via retriever.
            runCatching {
                retriever.setDataSource(file.absolutePath)
                if (durationMs <= 0L) {
                    durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull() ?: 0L
                }
                if (width <= 0) {
                    width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                        ?.toIntOrNull() ?: 0
                }
                if (height <= 0) {
                    height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                        ?.toIntOrNull() ?: 0
                }
                if (frameRate <= 0.0) {
                    frameRate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)
                        ?.toDoubleOrNull() ?: 30.0
                }
            }

            if (videoMime.isNullOrBlank() || width <= 0 || height <= 0 || durationMs <= 0L) {
                null
            } else {
                VideoTrackSpec(
                    mimeType = videoMime,
                    width = width,
                    height = height,
                    frameRate = frameRate.coerceAtLeast(1.0),
                    avcProfile = avcProfile,
                    avcLevel = avcLevel,
                    audioMimeType = audioMime
                ) to durationMs
            }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { extractor.release() }
            runCatching { retriever.release() }
        }
    }

    private fun MediaFormat.getIntegerOrZero(key: String): Int =
        if (containsKey(key)) runCatching { getInteger(key) }.getOrDefault(0) else 0

    private fun MediaFormat.getFrameRateOrZero(): Double {
        if (!containsKey(MediaFormat.KEY_FRAME_RATE)) return 0.0
        return runCatching { getInteger(MediaFormat.KEY_FRAME_RATE).toDouble() }
            .recoverCatching { getFloat(MediaFormat.KEY_FRAME_RATE).toDouble() }
            .getOrDefault(0.0)
    }
}
