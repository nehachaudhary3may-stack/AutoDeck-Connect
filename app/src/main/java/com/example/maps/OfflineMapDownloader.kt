package com.example.maps

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

/**
 * Resumable HTTP/HTTPS Offline Map Package downloader powered by OkHttp.
 *
 * - Never fabricates progress or pretends an offline map exists without an actual server URL.
 * - Checks real network availability via [ConnectivityManager].
 * - Supports HTTP `Range: bytes=<offset>-` partial resume using `.part` staging files.
 * - Verifies optional archive SHA-256 checksum, then feeds the downloaded package into the
 *   exact same [OfflineMapStorageManager.installPackageFromZipStream] pipeline as USB imports.
 */
class OfflineMapDownloader(
    context: Context,
    private val storageManager: OfflineMapStorageManager,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) {
    private val appContext = context.applicationContext
    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    @Volatile
    private var activeCall: Call? = null

    fun hasNetworkConnection(): Boolean {
        val cm = connectivityManager ?: return false
        return runCatching {
            val active = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(active) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
        }.getOrDefault(false)
    }

    fun hasPartialDownload(packageId: String): Long {
        val partFile = partFileFor(packageId)
        return if (partFile.isFile) partFile.length() else 0L
    }

    fun clearPartialDownload(packageId: String) {
        runCatching { partFileFor(packageId).delete() }
        runCatching { metaFileFor(packageId).delete() }
    }

    fun cancelActiveDownload() {
        runCatching { activeCall?.cancel() }
    }

    suspend fun downloadAndInstallPackage(
        packageId: String,
        regionLabel: String,
        archiveUrl: String,
        expectedArchiveSha256: String? = null,
        onProgress: (PackageInstallProgress) -> Unit
    ): PackageInstallOutcome = withContext(Dispatchers.IO) {
        val trimmedUrl = archiveUrl.trim()
        if (!trimmedUrl.startsWith("https://", ignoreCase = true) &&
            !trimmedUrl.startsWith("http://", ignoreCase = true)
        ) {
            return@withContext PackageInstallOutcome.Failed(
                title = "Invalid Package URL",
                reason = "Enter a valid HTTP or HTTPS offline map package URL (.zip)."
            )
        }

        if (!hasNetworkConnection()) {
            return@withContext PackageInstallOutcome.Failed(
                title = "No Internet Connection",
                reason = "Head unit is offline. Connect Wi-Fi/hotspot temporarily to download, or import from USB pendrive."
            )
        }

        val partFile = partFileFor(packageId)
        val metaFile = metaFileFor(packageId)
        val previousUrl = if (metaFile.isFile) metaFile.readText().lineSequence().firstOrNull() else null
        var resumeOffset = if (previousUrl == trimmedUrl && partFile.isFile) partFile.length() else 0L
        if (previousUrl != trimmedUrl && partFile.exists()) {
            partFile.delete()
            resumeOffset = 0L
        }

        onProgress(
            PackageInstallProgress(
                packageLabel = regionLabel,
                stage = PackageInstallStage.DOWNLOADING,
                bytesProcessed = resumeOffset,
                totalBytes = -1L,
                detail = if (resumeOffset > 0L) {
                    "Resuming download from ${MapPackageManifestParser.formatBytes(resumeOffset)}…"
                } else {
                    "Connecting to download server…"
                },
                canCancel = true
            )
        )

        val requestBuilder = Request.Builder().url(trimmedUrl)
        if (resumeOffset > 0L) {
            requestBuilder.addHeader("Range", "bytes=$resumeOffset-")
        }

        val call = client.newCall(requestBuilder.build())
        activeCall = call

        try {
            call.execute().use { response ->
                if (!response.isSuccessful && response.code != 206) {
                    return@withContext PackageInstallOutcome.Failed(
                        title = "Download Error (HTTP ${response.code})",
                        reason = "Server returned ${response.code} ${response.message}."
                    )
                }

                val isResumed206 = response.code == 206 && resumeOffset > 0L
                if (!isResumed206 && resumeOffset > 0L) {
                    // Server did not honor Range header; restart cleanly from byte 0.
                    partFile.delete()
                    resumeOffset = 0L
                }

                val body = response.body ?: return@withContext PackageInstallOutcome.Failed(
                    title = "Empty Server Response",
                    reason = "No map archive payload received."
                )
                val remainingBytes = body.contentLength()
                val totalBytes = if (remainingBytes > 0L) resumeOffset + remainingBytes else -1L

                // Check local free space before writing payload
                if (totalBytes > 0L) {
                    val avail = storageManager.availablePrivateStorageBytes()
                    val needed = (totalBytes * 2L) + MapPackageSpec.MIN_FREE_HEADROOM_BYTES
                    if (avail < needed) {
                        return@withContext PackageInstallOutcome.Failed(
                            title = "Insufficient Storage",
                            reason = "Needs ${MapPackageManifestParser.formatBytes(needed)}, " +
                                "only ${MapPackageManifestParser.formatBytes(avail)} free."
                        )
                    }
                }

                metaFile.writeText(trimmedUrl)
                var downloaded = resumeOffset
                val buffer = ByteArray(64 * 1024)
                body.byteStream().use { input ->
                    FileOutputStream(partFile, isResumed206).use { out ->
                        var read: Int
                        var lastUiEmitBytes = downloaded
                        while (input.read(buffer).also { read = it } != -1) {
                            coroutineContext.ensureActive()
                            out.write(buffer, 0, read)
                            downloaded += read
                            if (downloaded - lastUiEmitBytes >= 128 * 1024 || downloaded == totalBytes) {
                                lastUiEmitBytes = downloaded
                                onProgress(
                                    PackageInstallProgress(
                                        packageLabel = regionLabel,
                                        stage = PackageInstallStage.DOWNLOADING,
                                        bytesProcessed = downloaded,
                                        totalBytes = totalBytes,
                                        progressFraction = if (totalBytes > 0L) {
                                            (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.50f)
                                        } else 0.20f,
                                        detail = "Downloaded ${MapPackageManifestParser.formatBytes(downloaded)}" +
                                            if (totalBytes > 0L) " / ${MapPackageManifestParser.formatBytes(totalBytes)}" else "",
                                        canCancel = true
                                    )
                                )
                            }
                        }
                    }
                }

                // Optional archive-level SHA-256 verification before extraction
                if (!expectedArchiveSha256.isNullOrBlank()) {
                    onProgress(
                        PackageInstallProgress(
                            packageLabel = regionLabel,
                            stage = PackageInstallStage.VERIFYING,
                            bytesProcessed = downloaded,
                            totalBytes = downloaded,
                            progressFraction = 0.52f,
                            detail = "Verifying downloaded archive SHA-256…",
                            canCancel = true
                        )
                    )
                    val actualArchiveSha = MapPackageManifestParser.computeSha256(partFile)
                    if (!actualArchiveSha.equals(expectedArchiveSha256.trim(), ignoreCase = true)) {
                        clearPartialDownload(packageId)
                        return@withContext PackageInstallOutcome.Failed(
                            title = "Corrupt Download",
                            reason = "Downloaded archive SHA-256 mismatch. Partial file removed."
                        )
                    }
                }

                val installOutcome = partFile.inputStream().use { stream ->
                    storageManager.installPackageFromZipStream(
                        zipInputStream = stream,
                        sourceType = PackageInstallSource.IN_APP_DOWNLOAD,
                        displayLabel = regionLabel,
                        expectedArchiveBytes = partFile.length(),
                        onProgress = onProgress
                    )
                }

                if (installOutcome is PackageInstallOutcome.Success) {
                    clearPartialDownload(packageId)
                }
                installOutcome
            }
        } catch (ce: CancellationException) {
            PackageInstallOutcome.Cancelled("Download paused/cancelled. Progress saved for resume.")
        } catch (t: Throwable) {
            if (call.isCanceled()) {
                PackageInstallOutcome.Cancelled("Download paused/cancelled. Progress saved for resume.")
            } else {
                PackageInstallOutcome.Failed(
                    title = "Download Failed",
                    reason = t.message ?: "Network error while downloading map package."
                )
            }
        } finally {
            activeCall = null
        }
    }

    private fun partFileFor(packageId: String): File {
        val safeId = MapPackageManifestParser.sanitizeRelativePath(packageId)
        return File(storageManager.downloadsDir, "$safeId.zip.part")
    }

    private fun metaFileFor(packageId: String): File {
        val safeId = MapPackageManifestParser.sanitizeRelativePath(packageId)
        return File(storageManager.downloadsDir, "$safeId.part.meta")
    }
}
