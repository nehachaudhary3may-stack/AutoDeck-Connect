package com.example.maps

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.UUID
import java.util.zip.ZipInputStream
import kotlin.coroutines.coroutineContext

/**
 * Manages AutoDeck's private offline map storage inside `filesDir/autodeck_maps/`:
 * - Stores verified packages independently from the APK and external USB storage so
 *   pendrives can be unplugged immediately after installation.
 * - Stages imports/downloads in `staging/<txId>/`, verifies `manifest.json`, file sizes,
 *   SHA-256 checksums, tile containers, SQLite places schema, and routing graph files
 *   before atomically activating the package.
 * - Preserves user saved locations in `user_data/saved_places.sqlite` across package updates.
 */
class OfflineMapStorageManager(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val rootDir: File = File(appContext.filesDir, "autodeck_maps").apply { mkdirs() }
    val packagesDir: File = File(rootDir, "packages").apply { mkdirs() }
    val stagingDir: File = File(rootDir, "staging").apply { mkdirs() }
    val downloadsDir: File = File(rootDir, "downloads").apply { mkdirs() }
    val userDataDir: File = File(rootDir, "user_data").apply { mkdirs() }

    fun getActivePackageId(): String? = prefs.getString(KEY_ACTIVE_PACKAGE_ID, null)
        ?.takeIf { it.isNotBlank() }

    fun setActivePackageId(packageId: String?) {
        prefs.edit().apply {
            if (packageId.isNullOrBlank()) remove(KEY_ACTIVE_PACKAGE_ID)
            else putString(KEY_ACTIVE_PACKAGE_ID, packageId)
        }.apply()
    }

    fun availablePrivateStorageBytes(): Long =
        MapPackageManifestParser.availableStorageBytes(packagesDir)

    fun savedPlacesDbFile(): File = File(userDataDir, "saved_places.sqlite")

    fun listInstalledPackages(): List<InstalledMapPackage> {
        val dirs = packagesDir.listFiles()?.filter { it.isDirectory }.orEmpty()
        val activeId = getActivePackageId()
        val installed = dirs.mapNotNull { dir ->
            loadInstalledPackageFromDir(dir, isActive = dir.name == activeId)
        }.sortedByDescending { it.installedAtEpochMs }

        if (activeId != null && installed.none { it.manifest.packageId == activeId }) {
            setActivePackageId(installed.firstOrNull { it.integrity.isValid }?.manifest?.packageId)
        }
        return installed
    }

    fun getActivePackage(): InstalledMapPackage? {
        val list = listInstalledPackages()
        return list.firstOrNull { it.isActive && it.integrity.isValid }
            ?: list.firstOrNull { it.integrity.isValid }
    }

    fun deletePackage(packageId: String): Boolean {
        val safeId = MapPackageManifestParser.sanitizeRelativePath(packageId)
        val dir = File(packagesDir, safeId)
        val deleted = if (dir.exists()) dir.deleteRecursively() else false
        if (getActivePackageId() == safeId) {
            val nextActive = listInstalledPackages()
                .firstOrNull { it.integrity.isValid }
                ?.manifest?.packageId
            setActivePackageId(nextActive)
        }
        return deleted
    }

    fun cleanupStaleStaging() {
        stagingDir.listFiles()?.forEach { child ->
            runCatching { child.deleteRecursively() }
        }
    }

    fun createStagingTransactionDir(): File {
        cleanupStaleStaging()
        return File(stagingDir, UUID.randomUUID().toString()).apply { mkdirs() }
    }

    /**
     * Extracts an archive stream into staging with strict Zip-Slip protection, validates the
     * manifest and SHA-256 checksums, verifies SQLite/tile readability, and promotes the package
     * atomically into `packages/<packageId>/`.
     */
    suspend fun installPackageFromZipStream(
        zipInputStream: InputStream,
        sourceType: PackageInstallSource,
        displayLabel: String,
        expectedArchiveBytes: Long = -1L,
        onProgress: (PackageInstallProgress) -> Unit
    ): PackageInstallOutcome = withContext(Dispatchers.IO) {
        val txDir = createStagingTransactionDir()
        try {
            if (expectedArchiveBytes > 0L) {
                val needed = (expectedArchiveBytes * 2L) + MapPackageSpec.MIN_FREE_HEADROOM_BYTES
                val avail = availablePrivateStorageBytes()
                if (avail < needed) {
                    return@withContext PackageInstallOutcome.Failed(
                        title = "Insufficient Storage",
                        reason = "Requires at least ${MapPackageManifestParser.formatBytes(needed)}, " +
                            "but only ${MapPackageManifestParser.formatBytes(avail)} is available."
                    )
                }
            }

            onProgress(
                PackageInstallProgress(
                    packageLabel = displayLabel,
                    stage = PackageInstallStage.EXTRACTING,
                    totalBytes = expectedArchiveBytes,
                    detail = "Extracting offline map package…",
                    canCancel = true
                )
            )

            val buffer = ByteArray(64 * 1024)
            var extractedBytes = 0L
            ZipInputStream(zipInputStream.buffered(64 * 1024)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    coroutineContext.ensureActive()
                    val cleanName = entry.name.trim().replace('\\', '/').trimStart('/')
                    if (cleanName.isNotEmpty()) {
                        val dest = MapPackageManifestParser.resolveSafeChild(txDir, cleanName)
                        if (entry.isDirectory) {
                            dest.mkdirs()
                        } else {
                            dest.parentFile?.mkdirs()
                            FileOutputStream(dest).use { out ->
                                var read: Int
                                while (zis.read(buffer).also { read = it } != -1) {
                                    coroutineContext.ensureActive()
                                    out.write(buffer, 0, read)
                                    extractedBytes += read
                                }
                            }
                        }
                    }
                    zis.closeEntry()
                    onProgress(
                        PackageInstallProgress(
                            packageLabel = displayLabel,
                            stage = PackageInstallStage.EXTRACTING,
                            bytesProcessed = extractedBytes,
                            totalBytes = expectedArchiveBytes,
                            progressFraction = if (expectedArchiveBytes > 0L) {
                                (extractedBytes.toFloat() / expectedArchiveBytes.toFloat()).coerceIn(0f, 0.55f)
                            } else 0.25f,
                            detail = "Extracted ${MapPackageManifestParser.formatBytes(extractedBytes)}",
                            canCancel = true
                        )
                    )
                    entry = zis.nextEntry
                }
            }

            val normalizedRoot = unwrapSingleNestedManifestFolder(txDir)
            verifyAndPromoteStagingDirectory(
                stagingPackageDir = normalizedRoot,
                sourceType = sourceType,
                displayLabel = displayLabel,
                onProgress = onProgress
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            PackageInstallOutcome.Failed(
                title = "Invalid Map Archive",
                reason = t.message ?: "Unable to read or verify map archive."
            )
        } finally {
            runCatching { txDir.deleteRecursively() }
        }
    }

    /**
     * Validates a staged directory containing `manifest.json` and all package files, verifies
     * SHA-256 checksums, tests tile/SQLite readability, and activates into private storage.
     */
    suspend fun verifyAndPromoteStagingDirectory(
        stagingPackageDir: File,
        sourceType: PackageInstallSource,
        displayLabel: String,
        onProgress: (PackageInstallProgress) -> Unit
    ): PackageInstallOutcome = withContext(Dispatchers.IO) {
        try {
            coroutineContext.ensureActive()
            val manifestFile = File(stagingPackageDir, MapPackageSpec.FILE_MANIFEST)
            if (!manifestFile.isFile) {
                return@withContext PackageInstallOutcome.Failed(
                    title = "Missing Manifest",
                    reason = "Package does not contain a valid manifest.json at its root."
                )
            }

            val manifestResult = MapPackageManifestParser.parse(manifestFile.readText())
            val manifest = manifestResult.getOrElse { err ->
                return@withContext PackageInstallOutcome.Failed(
                    title = "Invalid Manifest",
                    reason = err.message ?: "manifest.json could not be parsed."
                )
            }

            // Storage headroom check
            val avail = availablePrivateStorageBytes()
            val needed = manifest.totalSizeBytes + MapPackageSpec.MIN_FREE_HEADROOM_BYTES
            if (avail < needed) {
                return@withContext PackageInstallOutcome.Failed(
                    title = "Insufficient Storage",
                    reason = "Package requires ${MapPackageManifestParser.formatBytes(needed)}, " +
                        "only ${MapPackageManifestParser.formatBytes(avail)} free."
                )
            }

            // Verify every declared file checksum and byte length
            val totalDeclaredBytes = manifest.files.sumOf { it.sizeBytes }.coerceAtLeast(1L)
            var verifiedBytes = 0L

            for (entry in manifest.files) {
                coroutineContext.ensureActive()
                val file = MapPackageManifestParser.resolveSafeChild(stagingPackageDir, entry.relativePath)
                if (!file.exists()) {
                    if (entry.required) {
                        return@withContext PackageInstallOutcome.Failed(
                            title = "Incomplete Package",
                            reason = "Required file missing: ${entry.relativePath}"
                        )
                    } else {
                        continue
                    }
                }
                if (!file.isFile) {
                    return@withContext PackageInstallOutcome.Failed(
                        title = "Corrupt Package",
                        reason = "Expected file but found directory: ${entry.relativePath}"
                    )
                }
                if (file.length() != entry.sizeBytes) {
                    return@withContext PackageInstallOutcome.Failed(
                        title = "Size Mismatch",
                        reason = "${entry.relativePath} size (${file.length()} B) does not match manifest (${entry.sizeBytes} B)."
                    )
                }

                onProgress(
                    PackageInstallProgress(
                        packageLabel = manifest.regionName,
                        stage = PackageInstallStage.VERIFYING,
                        bytesProcessed = verifiedBytes,
                        totalBytes = totalDeclaredBytes,
                        progressFraction = 0.55f + 0.30f * (verifiedBytes.toFloat() / totalDeclaredBytes.toFloat()),
                        detail = "Verifying SHA-256: ${entry.relativePath}",
                        canCancel = true
                    )
                )

                val actualSha = MapPackageManifestParser.computeSha256(file)
                if (!actualSha.equals(entry.sha256, ignoreCase = true)) {
                    return@withContext PackageInstallOutcome.Failed(
                        title = "Checksum Verification Failed",
                        reason = "Corrupt file detected: ${entry.relativePath} (SHA-256 mismatch)."
                    )
                }
                verifiedBytes += entry.sizeBytes
            }

            // Structural validation of tiles & places SQLite
            onProgress(
                PackageInstallProgress(
                    packageLabel = manifest.regionName,
                    stage = PackageInstallStage.VALIDATING_DATA,
                    progressFraction = 0.90f,
                    detail = "Validating map tiles, places SQLite & routing graph…",
                    canCancel = false
                )
            )
            val integrity = inspectPackageDirectory(stagingPackageDir, manifest)
            if (!integrity.isValid) {
                return@withContext PackageInstallOutcome.Failed(
                    title = "Package Data Validation Failed",
                    reason = integrity.issues.joinToString("\n").ifBlank {
                        "Package tiles or databases could not be opened."
                    }
                )
            }

            // Atomic activation into packages/<packageId>/
            onProgress(
                PackageInstallProgress(
                    packageLabel = manifest.regionName,
                    stage = PackageInstallStage.ACTIVATING,
                    progressFraction = 0.96f,
                    detail = "Activating ${manifest.regionName} offline map…",
                    canCancel = false
                )
            )

            val targetDir = File(packagesDir, manifest.packageId)
            val backupDir = File(packagesDir, "${manifest.packageId}.bak")
            if (backupDir.exists()) backupDir.deleteRecursively()
            if (targetDir.exists()) {
                check(targetDir.renameTo(backupDir)) { "Could not prepare existing package replacement." }
            }

            val moved = stagingPackageDir.renameTo(targetDir)
            if (!moved) {
                stagingPackageDir.copyRecursively(targetDir, overwrite = true)
            }
            if (backupDir.exists()) backupDir.deleteRecursively()

            writeInstallMetadata(targetDir, sourceType)
            setActivePackageId(manifest.packageId)

            val installed = loadInstalledPackageFromDir(targetDir, isActive = true)
                ?: return@withContext PackageInstallOutcome.Failed(
                    title = "Activation Error",
                    reason = "Package copied but failed post-activation verification."
                )

            onProgress(
                PackageInstallProgress(
                    packageLabel = manifest.regionName,
                    stage = PackageInstallStage.COMPLETED,
                    progressFraction = 1f,
                    detail = "${manifest.regionName} v${manifest.version} installed and active"
                )
            )
            PackageInstallOutcome.Success(installed)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            PackageInstallOutcome.Failed(
                title = "Package Verification Error",
                reason = t.message ?: "Unexpected verification failure."
            )
        }
    }

    fun inspectPackageDirectory(dir: File, manifest: MapPackageManifest): PackageIntegrityReport {
        val issues = mutableListOf<String>()

        val tileFile = MapPackageManifestParser.resolveSafeChild(dir, manifest.tileFile)
        val hasValidTiles = when (manifest.tileFormat) {
            MapTileFormat.MBTILES -> validateMbtilesFile(tileFile, issues)
            MapTileFormat.PMTILES -> validatePmtilesFile(tileFile, issues)
        }

        val placesFile = MapPackageManifestParser.resolveSafeChild(dir, manifest.placesFile)
        val hasValidPlaces = if (placesFile.isFile) {
            validatePlacesSqlite(placesFile, issues)
        } else {
            false
        }

        val routingDir = MapPackageManifestParser.resolveSafeChild(dir, manifest.routingDir)
        val hasRouting = routingDir.isDirectory &&
            (File(routingDir, "nodes").isFile && File(routingDir, "edges").isFile)

        val stylesDir = MapPackageManifestParser.resolveSafeChild(dir, manifest.stylesDir)
        val hasStyles = stylesDir.isDirectory &&
            (stylesDir.listFiles()?.any { it.isFile && it.extension.equals("json", true) } == true)

        val attrFile = MapPackageManifestParser.resolveSafeChild(dir, manifest.attributionFile)
        val hasAttr = attrFile.isFile && attrFile.length() > 0L

        if (!hasValidTiles) {
            if (issues.isEmpty()) issues.add("Missing or unreadable ${manifest.tileFile}.")
        }

        return PackageIntegrityReport(
            isValid = hasValidTiles && issues.isEmpty(),
            hasTiles = hasValidTiles,
            hasPlacesDatabase = hasValidPlaces,
            hasRoutingGraph = hasRouting,
            hasLocalStyles = hasStyles,
            hasAttribution = hasAttr,
            issues = issues
        )
    }

    private fun validateMbtilesFile(file: File, issues: MutableList<String>): Boolean {
        if (!file.isFile || file.length() < 1024L) {
            issues.add("Missing or empty MBTiles file: ${file.name}")
            return false
        }
        return runCatching {
            SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                val tables = HashSet<String>()
                db.rawQuery("SELECT name FROM sqlite_master WHERE type IN ('table','view')", null).use { c ->
                    while (c.moveToNext()) tables.add(c.getString(0).lowercase())
                }
                if (!tables.contains("tiles") || !tables.contains("metadata")) {
                    issues.add("MBTiles container missing required 'tiles' or 'metadata' tables.")
                    false
                } else {
                    true
                }
            }
        }.getOrElse { err ->
            issues.add("Unable to open MBTiles SQLite: ${err.message}")
            false
        }
    }

    private fun validatePmtilesFile(file: File, issues: MutableList<String>): Boolean {
        if (!file.isFile || file.length() < 127L) {
            issues.add("Missing or invalid PMTiles archive: ${file.name}")
            return false
        }
        return runCatching {
            val header = ByteArray(7)
            file.inputStream().use { it.read(header) }
            val magic = String(header, Charsets.US_ASCII)
            if (magic == "PMTiles") {
                true
            } else {
                issues.add("Invalid PMTiles file signature.")
                false
            }
        }.getOrElse { err ->
            issues.add("Unable to read PMTiles file: ${err.message}")
            false
        }
    }

    private fun validatePlacesSqlite(file: File, issues: MutableList<String>): Boolean {
        return runCatching {
            SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                var hasPlacesTable = false
                db.rawQuery(
                    "SELECT name FROM sqlite_master WHERE type='table' AND name='places'",
                    null
                ).use { c ->
                    hasPlacesTable = c.moveToFirst()
                }
                if (!hasPlacesTable) {
                    issues.add("places.sqlite is missing required 'places' table.")
                }
                hasPlacesTable
            }
        }.getOrElse { err ->
            issues.add("Unable to open places.sqlite: ${err.message}")
            false
        }
    }

    private fun loadInstalledPackageFromDir(dir: File, isActive: Boolean): InstalledMapPackage? {
        val manifestFile = File(dir, MapPackageSpec.FILE_MANIFEST)
        if (!manifestFile.isFile) return null
        val manifest = MapPackageManifestParser.parse(manifestFile.readText()).getOrNull() ?: return null
        val integrity = inspectPackageDirectory(dir, manifest)
        val meta = readInstallMetadata(dir)
        val dirSize = computeDirectorySize(dir)
        return InstalledMapPackage(
            manifest = manifest,
            directoryPath = dir.absolutePath,
            installedSizeBytes = dirSize,
            installedAtEpochMs = meta.first,
            sourceType = meta.second,
            isActive = isActive,
            integrity = integrity
        )
    }

    private fun unwrapSingleNestedManifestFolder(root: File): File {
        if (File(root, MapPackageSpec.FILE_MANIFEST).isFile) return root
        val subDirs = root.listFiles()?.filter { it.isDirectory }.orEmpty()
        if (subDirs.size == 1 && File(subDirs.first(), MapPackageSpec.FILE_MANIFEST).isFile) {
            return subDirs.first()
        }
        return root
    }

    private fun computeDirectorySize(file: File): Long {
        if (file.isFile) return file.length()
        return file.listFiles()?.sumOf { computeDirectorySize(it) } ?: 0L
    }

    private fun writeInstallMetadata(dir: File, sourceType: PackageInstallSource) {
        val file = File(dir, INSTALL_META_FILE)
        file.writeText("${System.currentTimeMillis()}|${sourceType.name}")
    }

    private fun readInstallMetadata(dir: File): Pair<Long, PackageInstallSource> {
        val file = File(dir, INSTALL_META_FILE)
        if (!file.isFile) return dir.lastModified() to PackageInstallSource.USB_PENDRIVE
        val parts = file.readText().trim().split('|')
        val ts = parts.getOrNull(0)?.toLongOrNull() ?: dir.lastModified()
        val src = runCatching {
            PackageInstallSource.valueOf(parts.getOrNull(1).orEmpty())
        }.getOrDefault(PackageInstallSource.USB_PENDRIVE)
        return ts to src
    }

    companion object {
        private const val PREFS_NAME = "autodeck_maps_prefs"
        private const val KEY_ACTIVE_PACKAGE_ID = "active_package_id"
        private const val INSTALL_META_FILE = ".autodeck_install_meta"
    }
}
