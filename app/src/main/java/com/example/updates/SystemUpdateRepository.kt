package com.example.updates

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.storage.StorageManager
import android.provider.OpenableColumns
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile

private val Context.systemUpdateDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "autodeck_update_centre"
)

data class NetworkStatusSnapshot(
    val isOnline: Boolean,
    val transportLabel: String
)

sealed interface OnlineCheckResult {
    data object NoEndpointConfigured : OnlineCheckResult
    data object Offline : OnlineCheckResult
    data class UpToDate(val manifest: RemoteUpdateManifest) : OnlineCheckResult
    data class UpdateAvailable(val manifest: RemoteUpdateManifest) : OnlineCheckResult
    data class Failed(
        val title: String,
        val detail: String,
        val recoveryHint: String
    ) : OnlineCheckResult
}

data class StagedImportOutcome(
    val importedPackage: ImportedUpdatePackage,
    val compatibilityReport: CompatibilityReport
)

/**
 * Offline-first repository for AutoDeck System Update Centre.
 *
 * - Reads genuine installed version, SDK, ABI, and signing certificate info via PackageManager.
 * - Checks internet connectivity genuinely via ConnectivityManager.
 * - Checks official HTTPS update manifests via OkHttp without auto-downloading or executing code.
 * - Imports APKs/manifests from USB exclusively through Android's zero-permission SAF picker,
 *   computes full streaming SHA-256 integrity checksums, verifies ZIP/APK structure, and evaluates
 *   real compatibility via PackageManager.getPackageArchiveInfo.
 * - Never requests REQUEST_INSTALL_PACKAGES and never silently installs or bypasses Android permissions.
 */
open class SystemUpdateRepository(
    context: Context
) {
    protected val appContext: Context = context.applicationContext

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private val stagingDir: File
        get() = File(appContext.cacheDir, STAGING_DIR_NAME)

    open fun readInstalledVersionInfo(): InstalledVersionInfo {
        val pm = appContext.packageManager
        val flags = signingInfoFlags()
        val info: PackageInfo? = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                    appContext.packageName,
                    PackageManager.PackageInfoFlags.of(flags.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(appContext.packageName, flags)
            }
        }.getOrNull()

        val versionName = info?.versionName?.takeIf { it.isNotBlank() } ?: "1.0"
        val versionCode = info?.let { extractVersionCode(it) } ?: 1L
        val minSdk = info?.applicationInfo?.let {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) it.minSdkVersion else 24
        } ?: 24
        val targetSdk = info?.applicationInfo?.targetSdkVersion ?: Build.VERSION.SDK_INT
        val certSha = info?.let { extractSigningCertSha256(it) }.orEmpty()
        val mfg = Build.MANUFACTURER?.trim().orEmpty()
        val model = Build.MODEL?.trim().orEmpty()
        val deviceLabel = listOf(mfg, model).filter { it.isNotBlank() }.joinToString(" ")
            .ifBlank { "Android Head Unit" }

        return InstalledVersionInfo(
            packageName = appContext.packageName,
            versionName = versionName,
            versionCode = versionCode,
            minSdkVersion = minSdk,
            targetSdkVersion = targetSdk,
            signingCertSha256 = certSha,
            androidRelease = Build.VERSION.RELEASE?.ifBlank { "Unknown" } ?: "Unknown",
            androidSdkInt = Build.VERSION.SDK_INT,
            deviceModel = deviceLabel,
            supportedAbis = Build.SUPPORTED_ABIS?.toList().orEmpty()
        )
    }

    open fun checkNetworkStatus(): NetworkStatusSnapshot = runCatching {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return NetworkStatusSnapshot(false, "Offline")
        val active = cm.activeNetwork ?: return NetworkStatusSnapshot(false, "Offline")
        val caps = cm.getNetworkCapabilities(active) ?: return NetworkStatusSnapshot(false, "Offline")
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val validated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        if (!hasInternet || !validated) {
            return NetworkStatusSnapshot(false, "No Internet")
        }
        val transport = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile Data"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Connected"
        }
        NetworkStatusSnapshot(true, transport)
    }.getOrDefault(NetworkStatusSnapshot(false, "Offline"))

    open fun detectRemovableUsbLabels(): List<String> = runCatching {
        val sm = appContext.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
            ?: return emptyList()
        sm.storageVolumes
            .filter { it.isRemovable && it.state == android.os.Environment.MEDIA_MOUNTED }
            .mapNotNull { vol ->
                vol.getDescription(appContext)?.trim()?.takeIf { it.isNotEmpty() } ?: "USB Drive"
            }
    }.getOrDefault(emptyList())

    open suspend fun loadManifestUrl(): String = withContext(Dispatchers.IO) {
        runCatching {
            appContext.systemUpdateDataStore.data.first()[KEY_MANIFEST_URL].orEmpty()
        }.getOrDefault("")
    }

    open suspend fun saveManifestUrl(url: String) = withContext(Dispatchers.IO) {
        appContext.systemUpdateDataStore.edit { prefs ->
            prefs[KEY_MANIFEST_URL] = url.trim()
        }
    }

    open suspend fun loadLastCheckedEpochMs(): Long = withContext(Dispatchers.IO) {
        runCatching {
            appContext.systemUpdateDataStore.data.first()[KEY_LAST_CHECKED_MS] ?: 0L
        }.getOrDefault(0L)
    }

    open suspend fun saveLastCheckedEpochMs(epochMs: Long) = withContext(Dispatchers.IO) {
        appContext.systemUpdateDataStore.edit { prefs ->
            prefs[KEY_LAST_CHECKED_MS] = epochMs
        }
    }

    open suspend fun loadHistory(): List<UpdateHistoryEntry> = withContext(Dispatchers.IO) {
        val raw = runCatching {
            appContext.systemUpdateDataStore.data.first()[KEY_HISTORY_JSON]
        }.getOrNull()
        UpdateManifestCodec.decodeHistory(raw)
    }

    open suspend fun appendHistory(entry: UpdateHistoryEntry): List<UpdateHistoryEntry> =
        withContext(Dispatchers.IO) {
            val existing = loadHistory()
            val updated = (listOf(entry) + existing).take(20)
            appContext.systemUpdateDataStore.edit { prefs ->
                prefs[KEY_HISTORY_JSON] = UpdateManifestCodec.encodeHistory(updated)
            }
            updated
        }

    open suspend fun checkOnlineManifest(
        manifestUrl: String,
        installed: InstalledVersionInfo
    ): OnlineCheckResult = withContext(Dispatchers.IO) {
        val cleanUrl = manifestUrl.trim()
        if (cleanUrl.isEmpty()) {
            return@withContext OnlineCheckResult.NoEndpointConfigured
        }
        val validatedUrl = UpdateManifestCodec.validateHttpsUrlStrict(cleanUrl)
            ?: return@withContext OnlineCheckResult.Failed(
                title = "Invalid Update Server URL",
                detail = "The configured manifest URL must use HTTPS without embedded credentials.",
                recoveryHint = "Update the manifest URL in settings or import an update package from USB offline."
            )
        if (!checkNetworkStatus().isOnline) {
            return@withContext OnlineCheckResult.Offline
        }

        val request = Request.Builder()
            .url(validatedUrl)
            .header("Accept", "application/json")
            .get()
            .build()

        val bodyString = try {
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext OnlineCheckResult.Failed(
                        title = "Update Check Failed (HTTP ${response.code})",
                        detail = "The update server returned status ${response.code} ${response.message}.",
                        recoveryHint = "Try again later or import a verified AutoDeck APK from USB."
                    )
                }
                val contentLength = response.body?.contentLength() ?: -1L
                if (contentLength > UpdateManifestCodec.MAX_MANIFEST_BYTES) {
                    return@withContext OnlineCheckResult.Failed(
                        title = "Manifest Too Large",
                        detail = "Server response exceeds the 256 KB manifest safety limit.",
                        recoveryHint = "Verify the configured URL points to an AutoDeck JSON manifest."
                    )
                }
                val bytes = response.body?.byteStream()?.use { stream ->
                    readBoundedBytes(stream, UpdateManifestCodec.MAX_MANIFEST_BYTES)
                } ?: return@withContext OnlineCheckResult.Failed(
                    title = "Empty Server Response",
                    detail = "No manifest data was received from the update server.",
                    recoveryHint = "Check the URL or use USB offline updates."
                )
                String(bytes, StandardCharsets.UTF_8)
            }
        } catch (e: Exception) {
            return@withContext OnlineCheckResult.Failed(
                title = "Unable to Reach Update Server",
                detail = e.localizedMessage?.takeIf { it.isNotBlank() } ?: "Connection timed out or failed.",
                recoveryHint = "Confirm internet access on the head unit or import a package from USB."
            )
        }

        when (val parsed = UpdateManifestCodec.parseManifest(bodyString, validatedUrl)) {
            is ManifestValidationResult.Invalid -> OnlineCheckResult.Failed(
                title = "Invalid Update Manifest",
                detail = parsed.reason,
                recoveryHint = "Ensure the endpoint serves a valid AutoDeck update JSON file."
            )
            is ManifestValidationResult.Valid -> {
                val manifest = parsed.manifest
                if (manifest.versionCode > installed.versionCode &&
                    manifest.packageName == installed.packageName
                ) {
                    OnlineCheckResult.UpdateAvailable(manifest)
                } else {
                    OnlineCheckResult.UpToDate(manifest)
                }
            }
        }
    }

    open suspend fun importManifestFromUri(uri: Uri): Result<RemoteUpdateManifest> =
        withContext(Dispatchers.IO) {
            runCatching {
                val raw = appContext.contentResolver.openInputStream(uri)?.use { stream ->
                    String(
                        readBoundedBytes(stream, UpdateManifestCodec.MAX_MANIFEST_BYTES),
                        StandardCharsets.UTF_8
                    )
                } ?: error("Unable to open the selected manifest file.")
                when (val parsed = UpdateManifestCodec.parseManifest(raw, uri.toString())) {
                    is ManifestValidationResult.Valid -> parsed.manifest
                    is ManifestValidationResult.Invalid -> error(parsed.reason)
                }
            }
        }

    open suspend fun importAndVerifyApkFromUri(
        uri: Uri,
        installed: InstalledVersionInfo,
        expectedManifest: RemoteUpdateManifest? = null,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): Result<StagedImportOutcome> = withContext(Dispatchers.IO) {
        val displayName = resolveDisplayName(uri) ?: "autodeck_update.apk"
        val reportedSize = resolveFileSize(uri)
        if (reportedSize > UpdateManifestCodec.MAX_APK_BYTES) {
            return@withContext Result.failure(
                IllegalArgumentException("Package exceeds the 512 MB safety limit.")
            )
        }

        runCatching {
            if (!stagingDir.exists()) {
                stagingDir.mkdirs()
            }
            val freeBytes = appContext.cacheDir.usableSpace
            if (reportedSize > 0L && freeBytes in 1L until (reportedSize + 16L * 1024L * 1024L)) {
                error("Insufficient free storage to safely copy and verify this package.")
            }

            val tempFile = File(stagingDir, "staging_tmp.apk")
            val finalFile = File(stagingDir, STAGED_APK_NAME)
            if (tempFile.exists()) tempFile.delete()

            onProgress(0.08f, "Copying package from USB to verification sandbox…")
            val digest = MessageDigest.getInstance("SHA-256")
            var totalBytes = 0L
            val header = ByteArray(4)
            var headerFilled = 0

            val input = appContext.contentResolver.openInputStream(uri)
                ?: error("Could not open the selected file. Reconnect the USB drive and try again.")

            try {
                input.use { stream ->
                    FileOutputStream(tempFile).use { out ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = stream.read(buffer)
                            if (read <= 0) break
                            totalBytes += read
                            if (totalBytes > UpdateManifestCodec.MAX_APK_BYTES) {
                                error("Package exceeds the 512 MB safety limit.")
                            }
                            if (headerFilled < 4) {
                                val take = minOf(4 - headerFilled, read)
                                System.arraycopy(buffer, 0, header, headerFilled, take)
                                headerFilled += take
                            }
                            digest.update(buffer, 0, read)
                            out.write(buffer, 0, read)
                            if (reportedSize > 0L) {
                                val frac = (totalBytes.toFloat() / reportedSize.toFloat()).coerceIn(0f, 1f)
                                onProgress(0.08f + frac * 0.52f, "Copying & hashing package…")
                            }
                        }
                        out.flush()
                    }
                }
            } catch (t: Throwable) {
                if (tempFile.exists()) tempFile.delete()
                throw t
            }

            if (totalBytes < 1024L) {
                tempFile.delete()
                error("Selected file is too small to be a valid Android APK package.")
            }

            if (finalFile.exists()) finalFile.delete()
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            }

            val sha256Hex = digest.digest().joinToString("") { "%02x".format(it) }
            val hasValidZipHeader = headerFilled == 4 &&
                header[0] == 0x50.toByte() &&
                header[1] == 0x4B.toByte() &&
                header[2] == 0x03.toByte() &&
                header[3] == 0x04.toByte()

            onProgress(0.68f, "Inspecting APK structure and native libraries…")
            var hasManifestEntry = false
            val nativeAbis = mutableSetOf<String>()
            if (hasValidZipHeader) {
                runCatching {
                    ZipFile(finalFile).use { zip ->
                        hasManifestEntry = zip.getEntry("AndroidManifest.xml") != null
                        val entries = zip.entries()
                        while (entries.hasMoreElements()) {
                            val name = entries.nextElement().name
                            if (name.startsWith("lib/") && name.endsWith(".so")) {
                                val parts = name.split("/")
                                if (parts.size >= 3 && parts[1].isNotBlank()) {
                                    nativeAbis.add(parts[1])
                                }
                            }
                        }
                    }
                }
            }

            onProgress(0.84f, "Checking version, signature, and Android OS compatibility…")
            val archiveInfo = readPackageArchiveInfo(finalFile.absolutePath)
            val archiveAppLabel = archiveInfo?.applicationInfo?.let { appInfo ->
                appInfo.sourceDir = finalFile.absolutePath
                appInfo.publicSourceDir = finalFile.absolutePath
                runCatching {
                    appContext.packageManager.getApplicationLabel(appInfo)?.toString()
                }.getOrNull()
            }
            val archiveMinSdk = archiveInfo?.applicationInfo?.let {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) it.minSdkVersion else null
            }

            val imported = ImportedUpdatePackage(
                displayName = displayName,
                sourceUriString = uri.toString(),
                stagedFilePath = finalFile.absolutePath,
                fileSizeBytes = totalBytes,
                sha256Hex = sha256Hex,
                expectedSha256Hex = expectedManifest?.sha256Hex?.takeIf { it.isNotBlank() },
                hasValidZipHeader = hasValidZipHeader,
                containsAndroidManifest = hasManifestEntry,
                archivePackageName = archiveInfo?.packageName,
                archiveAppLabel = archiveAppLabel,
                archiveVersionName = archiveInfo?.versionName,
                archiveVersionCode = archiveInfo?.let { extractVersionCode(it) },
                archiveMinSdk = archiveMinSdk,
                archiveTargetSdk = archiveInfo?.applicationInfo?.targetSdkVersion,
                archiveSigningCertSha256 = archiveInfo?.let { extractSigningCertSha256(it) }
                    ?.takeIf { it.isNotBlank() },
                archiveNativeAbis = nativeAbis.sorted(),
                importedAtEpochMs = System.currentTimeMillis()
            )

            onProgress(0.95f, "Evaluating upgrade safety report…")
            val report = UpdateCompatibilityEvaluator.evaluateImportedPackage(
                installed = installed,
                pkg = imported,
                manifest = expectedManifest
            )

            if (!report.overallCompatible) {
                // Keep package metadata visible so user sees why it failed, remove unsafe staged bytes
                runCatching { finalFile.delete() }
            }

            StagedImportOutcome(
                importedPackage = imported.copy(
                    stagedFilePath = if (report.overallCompatible) finalFile.absolutePath else ""
                ),
                compatibilityReport = report
            )
        }
    }

    open fun clearStagedPackage() {
        runCatching {
            val dir = stagingDir
            if (dir.exists()) {
                dir.listFiles()?.forEach { it.delete() }
            }
        }
    }

    private fun readPackageArchiveInfo(apkPath: String): PackageInfo? = runCatching {
        val pm = appContext.packageManager
        val flags = signingInfoFlags()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(apkPath, PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(apkPath, flags)
        }
    }.getOrNull()

    private fun signingInfoFlags(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }

    private fun extractVersionCode(info: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }

    private fun extractSigningCertSha256(info: PackageInfo): String {
        val sigBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo
            val sigs = when {
                signingInfo == null -> null
                signingInfo.hasMultipleSigners() -> signingInfo.apkContentsSigners
                else -> signingInfo.signingCertificateHistory
            }
            sigs?.firstOrNull()?.toByteArray()
        } else {
            @Suppress("DEPRECATION")
            info.signatures?.firstOrNull()?.toByteArray()
        }
        return sigBytes?.let { UpdateManifestCodec.sha256Hex(it) }.orEmpty()
    }

    private fun resolveDisplayName(uri: Uri): String? = runCatching {
        appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0)?.takeIf { it.isNotBlank() } else null
            }
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }

    private fun resolveFileSize(uri: Uri): Long = runCatching {
        appContext.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else -1L
            } ?: -1L
    }.getOrDefault(-1L)

    private fun readBoundedBytes(stream: InputStream, maxBytes: Int): ByteArray {
        val buffer = ByteArray(8 * 1024)
        var total = 0
        val out = java.io.ByteArrayOutputStream()
        while (true) {
            val read = stream.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                error("Response exceeded maximum allowed size (${maxBytes / 1024} KB).")
            }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    companion object {
        private const val STAGING_DIR_NAME = "autodeck_update_staging"
        private const val STAGED_APK_NAME = "verified_update.apk"
        private val KEY_MANIFEST_URL = stringPreferencesKey("update_manifest_url")
        private val KEY_LAST_CHECKED_MS = longPreferencesKey("update_last_checked_ms")
        private val KEY_HISTORY_JSON = stringPreferencesKey("update_history_json")
    }
}
