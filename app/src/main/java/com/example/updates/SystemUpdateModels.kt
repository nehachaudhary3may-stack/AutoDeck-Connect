package com.example.updates

import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.Locale

/**
 * Current AutoDeck installation details read directly from Android PackageManager & Build APIs.
 */
data class InstalledVersionInfo(
    val packageName: String = "",
    val versionName: String = "1.0",
    val versionCode: Long = 1L,
    val minSdkVersion: Int = 24,
    val targetSdkVersion: Int = 36,
    val signingCertSha256: String = "",
    val androidRelease: String = "",
    val androidSdkInt: Int = 29,
    val deviceModel: String = "Android Head Unit",
    val supportedAbis: List<String> = emptyList()
)

enum class UpdateSourceKind(val label: String) {
    ONLINE_MANIFEST("Online Check"),
    USB_PACKAGE("USB Package")
}

enum class UpdateStage {
    IDLE,
    CHECKING_ONLINE,
    IMPORTING_PACKAGE,
    VALIDATING_INTEGRITY,
    CHECKING_COMPATIBILITY,
    UPDATE_AVAILABLE,
    UP_TO_DATE,
    READY_FOR_MANUAL_INSTALL,
    FAILED
}

enum class CheckStatus {
    PASS,
    WARNING,
    FAIL,
    SKIPPED
}

data class IntegrityCheckItem(
    val id: String,
    val label: String,
    val detail: String,
    val status: CheckStatus
)

data class CompatibilityReport(
    val overallCompatible: Boolean,
    val canSafelyUpgrade: Boolean,
    val items: List<IntegrityCheckItem>,
    val isUpgrade: Boolean,
    val isDowngrade: Boolean,
    val isSameVersion: Boolean
)

/**
 * Parsed HTTPS or USB sidecar update manifest (never contains executable code).
 */
data class RemoteUpdateManifest(
    val versionName: String,
    val versionCode: Long,
    val releasedAt: String,
    val packageName: String,
    val minSdkVersion: Int,
    val sha256Hex: String,
    val fileSizeBytes: Long,
    val releaseNotes: List<String>,
    val downloadPageUrl: String? = null,
    val preservesSettings: Boolean = true,
    val minimumCompatibleVersionCode: Long = 0L,
    val sourceUrl: String = ""
)

/**
 * Metadata and integrity findings for an update APK imported safely via Android SAF from USB.
 */
data class ImportedUpdatePackage(
    val displayName: String,
    val sourceUriString: String,
    val stagedFilePath: String,
    val fileSizeBytes: Long,
    val sha256Hex: String,
    val expectedSha256Hex: String? = null,
    val hasValidZipHeader: Boolean = false,
    val containsAndroidManifest: Boolean = false,
    val archivePackageName: String? = null,
    val archiveAppLabel: String? = null,
    val archiveVersionName: String? = null,
    val archiveVersionCode: Long? = null,
    val archiveMinSdk: Int? = null,
    val archiveTargetSdk: Int? = null,
    val archiveSigningCertSha256: String? = null,
    val archiveNativeAbis: List<String> = emptyList(),
    val importedAtEpochMs: Long = 0L
)

data class UpdateHistoryEntry(
    val id: String,
    val timestampEpochMs: Long,
    val source: UpdateSourceKind,
    val versionLabel: String,
    val outcome: String,
    val summary: String
)

data class SystemUpdateUiState(
    val installed: InstalledVersionInfo = InstalledVersionInfo(),
    val stage: UpdateStage = UpdateStage.IDLE,
    val progressFraction: Float = 0f,
    val statusTitle: String = "Ready to check for updates",
    val statusDetail: String = "Check online when connected or import a signed AutoDeck APK from USB offline.",
    val isOnline: Boolean = false,
    val networkTransportLabel: String = "Offline",
    val manifestUrl: String = "",
    val removableUsbCount: Int = 0,
    val removableUsbLabels: List<String> = emptyList(),
    val lastCheckedEpochMs: Long = 0L,
    val remoteManifest: RemoteUpdateManifest? = null,
    val importedPackage: ImportedUpdatePackage? = null,
    val sidecarManifest: RemoteUpdateManifest? = null,
    val compatibilityReport: CompatibilityReport? = null,
    val releaseNotes: List<String> = emptyList(),
    val errorTitle: String? = null,
    val errorDetail: String? = null,
    val recoveryHint: String? = null,
    val noticeMessage: String? = null,
    val isBackupInProgress: Boolean = false,
    val lastBackupLabel: String? = null,
    val history: List<UpdateHistoryEntry> = emptyList(),
    val showManualInstallDialog: Boolean = false,
    val showEndpointConfigDialog: Boolean = false
) {
    val isBusy: Boolean
        get() = stage == UpdateStage.CHECKING_ONLINE ||
            stage == UpdateStage.IMPORTING_PACKAGE ||
            stage == UpdateStage.VALIDATING_INTEGRITY ||
            stage == UpdateStage.CHECKING_COMPATIBILITY ||
            isBackupInProgress

    val activeManifest: RemoteUpdateManifest?
        get() = sidecarManifest ?: remoteManifest

    val hasVerifiedPackageReady: Boolean
        get() = stage == UpdateStage.READY_FOR_MANUAL_INSTALL &&
            importedPackage != null &&
            compatibilityReport?.overallCompatible == true
}

sealed interface ManifestValidationResult {
    data class Valid(val manifest: RemoteUpdateManifest) : ManifestValidationResult
    data class Invalid(val reason: String) : ManifestValidationResult
}

object UpdateManifestCodec {

    const val MAX_MANIFEST_BYTES = 256 * 1024 // 256 KB
    const val MAX_APK_BYTES = 512L * 1024L * 1024L // 512 MB safety ceiling
    private val SHA256_REGEX = Regex("^[a-f0-9]{64}$")

    /**
     * Strictly permits only HTTPS URLs without embedded credentials to prevent tampering or leaks.
     */
    fun validateHttpsUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return null
        val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return null
        if (!uri.scheme.equals("https", ignoreCase = true)) return null
        val host = uri.host?.trim().orEmpty()
        if (host.isEmpty() || host.contains(" ")) return null
        if (!uri.userInfo.isNullOrEmpty()) return null
        return trimmed
    }

    /**
     * Also usable in pure JVM tests without Android Uri quirks.
     */
    fun validateHttpsUrlStrict(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return null
        if (!trimmed.startsWith("https://", ignoreCase = true)) return null
        val parsed = runCatching { java.net.URI(trimmed) }.getOrNull() ?: return null
        if (!parsed.scheme.equals("https", ignoreCase = true)) return null
        val host = parsed.host?.trim().orEmpty()
        if (host.isEmpty() || host.contains(" ")) return null
        if (!parsed.userInfo.isNullOrEmpty()) return null
        return trimmed
    }

    fun parseManifest(rawJson: String?, sourceUrl: String = ""): ManifestValidationResult {
        if (rawJson.isNullOrBlank()) {
            return ManifestValidationResult.Invalid("Update manifest is empty.")
        }
        if (rawJson.toByteArray(Charsets.UTF_8).size > MAX_MANIFEST_BYTES) {
            return ManifestValidationResult.Invalid("Update manifest exceeds the 256 KB safety limit.")
        }
        val obj = runCatching { JSONObject(rawJson) }.getOrNull()
            ?: return ManifestValidationResult.Invalid("Update manifest is not valid JSON.")

        val versionName = obj.optString("versionName", "").trim()
        val versionCode = obj.optLong("versionCode", -1L)
        val packageName = obj.optString("packageName", "").trim()
        val releasedAt = obj.optString("releasedAt", "").trim().ifBlank { "Unspecified date" }
        val minSdk = obj.optInt("minSdkVersion", 24).coerceAtLeast(1)
        val sha256Raw = obj.optString("sha256", "").trim().lowercase(Locale.ROOT)
        val fileSizeBytes = obj.optLong("fileSizeBytes", 0L)
        val preservesSettings = obj.optBoolean("preservesSettings", true)
        val minCompatCode = obj.optLong("minimumCompatibleVersionCode", 0L).coerceAtLeast(0L)

        if (versionName.isEmpty() || versionName.length > 48) {
            return ManifestValidationResult.Invalid("Manifest is missing a valid versionName.")
        }
        if (versionCode <= 0L) {
            return ManifestValidationResult.Invalid("Manifest is missing a valid positive versionCode.")
        }
        if (packageName.isEmpty() || !packageName.contains(".")) {
            return ManifestValidationResult.Invalid("Manifest is missing a valid Android packageName.")
        }
        if (sha256Raw.isNotEmpty() && !SHA256_REGEX.matches(sha256Raw)) {
            return ManifestValidationResult.Invalid("Manifest SHA-256 checksum format is invalid (expected 64 hex characters).")
        }
        if (fileSizeBytes < 0L || fileSizeBytes > MAX_APK_BYTES) {
            return ManifestValidationResult.Invalid("Manifest fileSizeBytes is outside the supported limit.")
        }

        val downloadPageRaw = obj.optString("downloadPageUrl", "").trim()
        val safeDownloadUrl = if (downloadPageRaw.isNotEmpty()) {
            validateHttpsUrlStrict(downloadPageRaw)
                ?: return ManifestValidationResult.Invalid("Manifest downloadPageUrl must use HTTPS.")
        } else {
            null
        }

        val notes = mutableListOf<String>()
        val notesArray = obj.optJSONArray("releaseNotes")
        if (notesArray != null) {
            val count = notesArray.length().coerceAtMost(40)
            for (i in 0 until count) {
                val item = notesArray.optString(i, "").trim()
                if (item.isNotEmpty()) {
                    notes.add(item.take(240))
                }
            }
        } else {
            val singleNote = obj.optString("releaseNotes", "").trim()
            if (singleNote.isNotEmpty()) {
                singleNote.lines().map { it.trim() }.filter { it.isNotEmpty() }.take(40).forEach {
                    notes.add(it.take(240))
                }
            }
        }

        return ManifestValidationResult.Valid(
            RemoteUpdateManifest(
                versionName = versionName,
                versionCode = versionCode,
                releasedAt = releasedAt,
                packageName = packageName,
                minSdkVersion = minSdk,
                sha256Hex = sha256Raw,
                fileSizeBytes = fileSizeBytes,
                releaseNotes = notes,
                downloadPageUrl = safeDownloadUrl,
                preservesSettings = preservesSettings,
                minimumCompatibleVersionCode = minCompatCode,
                sourceUrl = sourceUrl
            )
        )
    }

    fun encodeHistory(entries: List<UpdateHistoryEntry>): String {
        val arr = JSONArray()
        entries.take(20).forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("ts", e.timestampEpochMs)
                    put("source", e.source.name)
                    put("version", e.versionLabel)
                    put("outcome", e.outcome)
                    put("summary", e.summary)
                }
            )
        }
        return arr.toString()
    }

    fun decodeHistory(rawJson: String?): List<UpdateHistoryEntry> {
        if (rawJson.isNullOrBlank()) return emptyList()
        val arr = runCatching { JSONArray(rawJson) }.getOrNull() ?: return emptyList()
        val list = mutableListOf<UpdateHistoryEntry>()
        for (i in 0 until arr.length().coerceAtMost(20)) {
            val o = arr.optJSONObject(i) ?: continue
            val srcName = o.optString("source", UpdateSourceKind.USB_PACKAGE.name)
            val src = UpdateSourceKind.entries.firstOrNull { it.name == srcName } ?: UpdateSourceKind.USB_PACKAGE
            list.add(
                UpdateHistoryEntry(
                    id = o.optString("id", "hist_$i"),
                    timestampEpochMs = o.optLong("ts", 0L),
                    source = src,
                    versionLabel = o.optString("version", "Unknown"),
                    outcome = o.optString("outcome", "Info"),
                    summary = o.optString("summary", "")
                )
            )
        }
        return list
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(Locale.ROOT, it) }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
            mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
            kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
            else -> "$bytes B"
        }
    }

    fun shortFingerprint(sha256: String): String {
        val clean = sha256.trim().uppercase(Locale.ROOT)
        if (clean.length < 16) return clean.ifBlank { "Unavailable" }
        return "${clean.take(8)}…${clean.takeLast(8)}"
    }
}

/**
 * Pure, deterministic compatibility & integrity evaluator shared by USB import, online check,
 * and unit tests. Never claims a package is compatible unless every critical gate passes.
 */
object UpdateCompatibilityEvaluator {

    fun evaluateManifestOnly(
        installed: InstalledVersionInfo,
        manifest: RemoteUpdateManifest
    ): CompatibilityReport {
        val items = mutableListOf<IntegrityCheckItem>()
        val pkgMatch = manifest.packageName == installed.packageName
        items += IntegrityCheckItem(
            id = "package_id",
            label = "Application Identity",
            detail = if (pkgMatch) {
                "Matches installed package (${manifest.packageName})."
            } else {
                "Package mismatch: manifest is for ${manifest.packageName}, installed app is ${installed.packageName}."
            },
            status = if (pkgMatch) CheckStatus.PASS else CheckStatus.FAIL
        )

        val sdkOk = manifest.minSdkVersion <= installed.androidSdkInt
        items += IntegrityCheckItem(
            id = "android_sdk",
            label = "Android OS Compatibility",
            detail = if (sdkOk) {
                "Requires API ${manifest.minSdkVersion}+ (this device runs API ${installed.androidSdkInt})."
            } else {
                "Requires API ${manifest.minSdkVersion}+, higher than this device's API ${installed.androidSdkInt}."
            },
            status = if (sdkOk) CheckStatus.PASS else CheckStatus.FAIL
        )

        val isUpgrade = manifest.versionCode > installed.versionCode
        val isSame = manifest.versionCode == installed.versionCode
        val isDowngrade = manifest.versionCode < installed.versionCode
        items += IntegrityCheckItem(
            id = "version_order",
            label = "Version Comparison",
            detail = when {
                isUpgrade -> "Upgrade from ${installed.versionName} (${installed.versionCode}) to ${manifest.versionName} (${manifest.versionCode})."
                isSame -> "Same build code (${manifest.versionCode}) as installed version."
                else -> "Older build code (${manifest.versionCode}) than installed (${installed.versionCode}). Android blocks downgrades without uninstalling."
            },
            status = when {
                isUpgrade -> CheckStatus.PASS
                isSame -> CheckStatus.WARNING
                else -> CheckStatus.FAIL
            }
        )

        val schemaOk = manifest.minimumCompatibleVersionCode <= 0L ||
            installed.versionCode >= manifest.minimumCompatibleVersionCode
        items += IntegrityCheckItem(
            id = "settings_compat",
            label = "Settings Preservation",
            detail = when {
                !manifest.preservesSettings -> "Manifest indicates settings reset may be required. Create a backup first."
                !schemaOk -> "Installed build (${installed.versionCode}) is older than the minimum direct-upgrade build (${manifest.minimumCompatibleVersionCode})."
                else -> "Compatible with in-place upgrade — user preferences should remain intact."
            },
            status = if (manifest.preservesSettings && schemaOk) CheckStatus.PASS else CheckStatus.WARNING
        )

        items += IntegrityCheckItem(
            id = "checksum_present",
            label = "Published SHA-256 Checksum",
            detail = if (manifest.sha256Hex.isNotBlank()) {
                "Published checksum: ${UpdateManifestCodec.shortFingerprint(manifest.sha256Hex)}"
            } else {
                "No SHA-256 checksum published in manifest. Verify source carefully."
            },
            status = if (manifest.sha256Hex.isNotBlank()) CheckStatus.PASS else CheckStatus.WARNING
        )

        val noFail = items.none { it.status == CheckStatus.FAIL }
        return CompatibilityReport(
            overallCompatible = noFail,
            canSafelyUpgrade = noFail && isUpgrade && manifest.preservesSettings && schemaOk,
            items = items,
            isUpgrade = isUpgrade,
            isDowngrade = isDowngrade,
            isSameVersion = isSame
        )
    }

    fun evaluateImportedPackage(
        installed: InstalledVersionInfo,
        pkg: ImportedUpdatePackage,
        manifest: RemoteUpdateManifest? = null
    ): CompatibilityReport {
        val items = mutableListOf<IntegrityCheckItem>()

        // 1. Archive structure & ZIP/APK integrity
        val archiveOk = pkg.hasValidZipHeader && pkg.containsAndroidManifest && pkg.archivePackageName != null
        items += IntegrityCheckItem(
            id = "archive_structure",
            label = "Package Structure",
            detail = if (archiveOk) {
                "Valid APK archive (${UpdateManifestCodec.formatBytes(pkg.fileSizeBytes)}) containing AndroidManifest.xml."
            } else {
                "File is not a valid or readable Android APK package."
            },
            status = if (archiveOk) CheckStatus.PASS else CheckStatus.FAIL
        )

        // 2. SHA-256 Integrity Checksum
        val expectedHash = (pkg.expectedSha256Hex ?: manifest?.sha256Hex)
            ?.trim()
            ?.lowercase(Locale.ROOT)
            ?.takeIf { it.isNotEmpty() }
        val computedHash = pkg.sha256Hex.trim().lowercase(Locale.ROOT)
        items += when {
            expectedHash != null && computedHash == expectedHash -> IntegrityCheckItem(
                id = "sha256",
                label = "SHA-256 Checksum",
                detail = "Verified match (${UpdateManifestCodec.shortFingerprint(computedHash)}).",
                status = CheckStatus.PASS
            )
            expectedHash != null -> IntegrityCheckItem(
                id = "sha256",
                label = "SHA-256 Checksum",
                detail = "Checksum mismatch! File ${UpdateManifestCodec.shortFingerprint(computedHash)} does not match expected ${UpdateManifestCodec.shortFingerprint(expectedHash)}.",
                status = CheckStatus.FAIL
            )
            else -> IntegrityCheckItem(
                id = "sha256",
                label = "SHA-256 Checksum",
                detail = "Computed ${UpdateManifestCodec.shortFingerprint(computedHash)}. Import an update manifest .json to cross-verify against a published hash.",
                status = CheckStatus.WARNING
            )
        }

        // 3. Package Identity Check
        val pkgName = pkg.archivePackageName
        val pkgMatch = !pkgName.isNullOrBlank() && pkgName == installed.packageName
        items += IntegrityCheckItem(
            id = "package_id",
            label = "Application Identity",
            detail = when {
                pkgName.isNullOrBlank() -> "Could not read package name from APK manifest."
                pkgMatch -> "Matches installed AutoDeck package ($pkgName)."
                else -> "Mismatch: APK is for $pkgName, but installed AutoDeck is ${installed.packageName}."
            },
            status = if (pkgMatch) CheckStatus.PASS else CheckStatus.FAIL
        )

        // 4. Signing Certificate Match (essential for in-place upgrade that preserves settings!)
        val installedCert = installed.signingCertSha256.trim().lowercase(Locale.ROOT)
        val archiveCert = pkg.archiveSigningCertSha256?.trim()?.lowercase(Locale.ROOT).orEmpty()
        items += when {
            installedCert.isNotEmpty() && archiveCert.isNotEmpty() && installedCert == archiveCert -> IntegrityCheckItem(
                id = "signing_cert",
                label = "Signing Certificate",
                detail = "Signature matches installed AutoDeck (${UpdateManifestCodec.shortFingerprint(archiveCert)}). In-place update preserves app data.",
                status = CheckStatus.PASS
            )
            installedCert.isNotEmpty() && archiveCert.isNotEmpty() -> IntegrityCheckItem(
                id = "signing_cert",
                label = "Signing Certificate",
                detail = "Signature mismatch (${UpdateManifestCodec.shortFingerprint(archiveCert)} vs ${UpdateManifestCodec.shortFingerprint(installedCert)}). Android rejects updates signed with a different key.",
                status = CheckStatus.FAIL
            )
            else -> IntegrityCheckItem(
                id = "signing_cert",
                label = "Signing Certificate",
                detail = "Could not inspect signing certificate on this platform. Android Package Installer will enforce signature verification during install.",
                status = CheckStatus.WARNING
            )
        }

        // 5. Version Order Check
        val archiveCode = pkg.archiveVersionCode
        val isUpgrade = archiveCode != null && archiveCode > installed.versionCode
        val isSame = archiveCode != null && archiveCode == installed.versionCode
        val isDowngrade = archiveCode != null && archiveCode < installed.versionCode
        items += IntegrityCheckItem(
            id = "version_order",
            label = "Version Comparison",
            detail = when {
                archiveCode == null -> "Version code could not be read from package."
                isUpgrade -> "Upgrade from ${installed.versionName} (${installed.versionCode}) to ${pkg.archiveVersionName ?: "?"} ($archiveCode)."
                isSame -> "Same build code ($archiveCode) as currently installed version."
                else -> "Downgrade ($archiveCode < ${installed.versionCode}). Android blocks downgrades to protect app data."
            },
            status = when {
                archiveCode == null -> CheckStatus.FAIL
                isUpgrade -> CheckStatus.PASS
                isSame -> CheckStatus.WARNING
                else -> CheckStatus.FAIL
            }
        )

        // 6. Android OS Compatibility
        val archiveMinSdk = pkg.archiveMinSdk
        items += when {
            archiveMinSdk == null -> IntegrityCheckItem(
                id = "android_sdk",
                label = "Android OS Compatibility",
                detail = "Could not determine minSdkVersion; device runs Android API ${installed.androidSdkInt}.",
                status = CheckStatus.WARNING
            )
            archiveMinSdk <= installed.androidSdkInt -> IntegrityCheckItem(
                id = "android_sdk",
                label = "Android OS Compatibility",
                detail = "Compatible (requires API $archiveMinSdk+, device runs API ${installed.androidSdkInt}).",
                status = CheckStatus.PASS
            )
            else -> IntegrityCheckItem(
                id = "android_sdk",
                label = "Android OS Compatibility",
                detail = "Incompatible: requires Android API $archiveMinSdk+, but this head unit runs API ${installed.androidSdkInt}.",
                status = CheckStatus.FAIL
            )
        }

        // 7. Native ABI Compatibility (only fails if APK bundles native libs with zero overlap)
        val apkAbis = pkg.archiveNativeAbis
        val devAbis = installed.supportedAbis
        if (apkAbis.isNotEmpty() && devAbis.isNotEmpty()) {
            val shared = apkAbis.intersect(devAbis.toSet())
            items += IntegrityCheckItem(
                id = "abi_compat",
                label = "Processor ABI Compatibility",
                detail = if (shared.isNotEmpty()) {
                    "Compatible native libraries: ${shared.joinToString(", ")}."
                } else {
                    "Incompatible native ABIs (${apkAbis.joinToString(", ")}) for this device (${devAbis.joinToString(", ")})."
                },
                status = if (shared.isNotEmpty()) CheckStatus.PASS else CheckStatus.FAIL
            )
        } else {
            items += IntegrityCheckItem(
                id = "abi_compat",
                label = "Processor ABI Compatibility",
                detail = "Architecture-neutral package or ABI check not restricted.",
                status = CheckStatus.PASS
            )
        }

        // 8. Settings preservation hint
        val schemaOk = manifest == null ||
            manifest.minimumCompatibleVersionCode <= 0L ||
            installed.versionCode >= manifest.minimumCompatibleVersionCode
        val settingsPreserved = (manifest?.preservesSettings ?: true) && schemaOk && pkgMatch &&
            (installedCert.isEmpty() || archiveCert.isEmpty() || installedCert == archiveCert) && !isDowngrade
        items += IntegrityCheckItem(
            id = "settings_compat",
            label = "Settings Preservation",
            detail = if (settingsPreserved) {
                "In-place upgrade retains preferences and vehicle records. A pre-update backup is still recommended."
            } else {
                "Settings cannot be guaranteed intact for this package. Create a backup before taking any action."
            },
            status = if (settingsPreserved) CheckStatus.PASS else CheckStatus.WARNING
        )

        val overallCompatible = items.none { it.status == CheckStatus.FAIL }
        return CompatibilityReport(
            overallCompatible = overallCompatible,
            canSafelyUpgrade = overallCompatible && isUpgrade && settingsPreserved,
            items = items,
            isUpgrade = isUpgrade,
            isDowngrade = isDowngrade,
            isSameVersion = isSame
        )
    }
}
