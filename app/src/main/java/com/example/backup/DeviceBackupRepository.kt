package com.example.backup

import android.content.Context
import android.net.Uri
import android.os.Build
import com.example.data.LauncherPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets

/**
 * Offline multi-backup vault and SAF-based USB import/export repository.
 *
 * - Stores multiple versioned `.json` backups inside app-private storage (`filesDir/autodeck_backups`).
 * - Exports/imports via Android Storage Access Framework (`CreateDocument` / `OpenDocument`)
 *   so drivers can save directly to USB storage without broad storage permissions.
 * - Strictly validates format, version, sensitive-key rules, and SHA-256 checksum before
 *   saving imports or restoring settings.
 */
open class DeviceBackupRepository(
    context: Context,
    private val preferencesRepository: LauncherPreferencesRepository = LauncherPreferencesRepository(context)
) {

    protected val appContext: Context = context.applicationContext
    private val backupDir: File = File(appContext.filesDir, BACKUP_DIR_NAME)

    open fun getAppVersionName(): String = runCatching {
        val pm = appContext.packageManager
        val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(
                appContext.packageName,
                android.content.pm.PackageManager.PackageInfoFlags.of(0L)
            )
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(appContext.packageName, 0)
        }
        info.versionName?.takeIf { it.isNotBlank() } ?: "1.0"
    }.getOrDefault("1.0")

    private fun getDeviceModelLabel(): String {
        val mfg = Build.MANUFACTURER?.trim().orEmpty()
        val model = Build.MODEL?.trim().orEmpty()
        return listOf(mfg, model).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "Android Head Unit" }
    }

    open suspend fun createBackup(
        backupName: String,
        sections: Set<BackupSection>
    ): Result<SavedBackupMetadata> = withContext(Dispatchers.IO) {
        if (sections.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Select at least one section to back up."))
        }
        runCatching {
            val payload = preferencesRepository.exportBackupPayload(sections)
            val orderedSections = BackupSection.entries.filter { it in sections && payload.optJSONObject(it.key) != null }
            if (orderedSections.isEmpty()) {
                error("No settings are available to back up yet.")
            }
            val now = System.currentTimeMillis()
            val envelope = BackupCodec.createEnvelope(
                backupName = backupName,
                appVersionName = getAppVersionName(),
                deviceModel = getDeviceModelLabel(),
                payload = payload,
                includedSections = orderedSections,
                createdAtEpochMs = now
            )
            val encoded = BackupCodec.encodeBackup(envelope)
            ensureBackupDir()
            val file = uniqueBackupFile(BackupCodec.buildSuggestedFileName(envelope.backupName, now))
            file.writeText(encoded, StandardCharsets.UTF_8)
            SavedBackupMetadata(
                fileName = file.name,
                backupId = envelope.backupId,
                backupName = envelope.backupName,
                createdAtEpochMs = envelope.createdAtEpochMs,
                appVersionName = envelope.appVersionName,
                schemaVersion = envelope.schemaVersion,
                sizeBytes = file.length(),
                includedSections = envelope.includedSections,
                isValid = true
            )
        }
    }

    open suspend fun listSavedBackups(): List<SavedBackupMetadata> = withContext(Dispatchers.IO) {
        if (!backupDir.exists()) return@withContext emptyList()
        val files = backupDir.listFiles { f -> f.isFile && f.name.endsWith(".json", ignoreCase = true) }
            .orEmpty()
        files.map { file ->
            val raw = runCatching { file.readText(StandardCharsets.UTF_8) }.getOrNull()
            when (val res = BackupCodec.validateAndDecodeBackup(raw)) {
                is BackupValidationResult.Valid -> {
                    val env = res.envelope
                    SavedBackupMetadata(
                        fileName = file.name,
                        backupId = env.backupId,
                        backupName = env.backupName,
                        createdAtEpochMs = env.createdAtEpochMs,
                        appVersionName = env.appVersionName,
                        schemaVersion = env.schemaVersion,
                        sizeBytes = file.length(),
                        includedSections = env.includedSections,
                        isValid = true
                    )
                }
                is BackupValidationResult.Invalid -> SavedBackupMetadata(
                    fileName = file.name,
                    backupId = "",
                    backupName = file.nameWithoutExtension,
                    createdAtEpochMs = file.lastModified(),
                    appVersionName = "Unknown",
                    schemaVersion = 0,
                    sizeBytes = file.length(),
                    includedSections = emptyList(),
                    isValid = false,
                    validationError = res.reason
                )
            }
        }.sortedByDescending { it.createdAtEpochMs }
    }

    open suspend fun readAndValidateSavedBackup(fileName: String): BackupValidationResult = withContext(Dispatchers.IO) {
        val safeName = File(fileName).name
        val target = File(backupDir, safeName)
        if (!target.exists() || !target.isFile) {
            return@withContext BackupValidationResult.Invalid("Backup file no longer exists.")
        }
        val raw = runCatching { target.readText(StandardCharsets.UTF_8) }.getOrElse {
            return@withContext BackupValidationResult.Invalid("Unable to read backup file from device storage.")
        }
        BackupCodec.validateAndDecodeBackup(raw)
    }

    open suspend fun deleteSavedBackup(fileName: String): Boolean = withContext(Dispatchers.IO) {
        val safeName = File(fileName).name
        val target = File(backupDir, safeName)
        target.exists() && target.delete()
    }

    open suspend fun exportBackupToUri(fileName: String, destinationUri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        val validation = readAndValidateSavedBackup(fileName)
        if (validation is BackupValidationResult.Invalid) {
            return@withContext Result.failure(IllegalStateException("Cannot export invalid backup: ${validation.reason}"))
        }
        val safeName = File(fileName).name
        val source = File(backupDir, safeName)
        runCatching {
            val bytes = source.readBytes()
            appContext.contentResolver.openOutputStream(destinationUri, "wt")?.use { out ->
                out.write(bytes)
                out.flush()
            } ?: error("Unable to write to the selected USB or storage location.")
        }
    }

    open suspend fun importAndValidateFromUri(sourceUri: Uri): BackupValidationResult = withContext(Dispatchers.IO) {
        val raw = runCatching {
            appContext.contentResolver.openInputStream(sourceUri)?.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(4096)
                var total = 0
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > BackupCodec.MAX_BACKUP_FILE_BYTES) {
                        return@runCatching null to "Backup file exceeds 2 MB limit."
                    }
                    out.write(buf, 0, read)
                }
                String(out.toByteArray(), StandardCharsets.UTF_8) to null
            } ?: (null to "Unable to open selected backup file.")
        }.getOrElse { ex ->
            null to (ex.message ?: "Unable to read backup file.")
        }

        val content = raw.first
        if (content == null) {
            return@withContext BackupValidationResult.Invalid(raw.second ?: "Unable to read backup file.")
        }
        BackupCodec.validateAndDecodeBackup(content)
    }

    open suspend fun saveValidatedEnvelope(envelope: BackupEnvelope): Result<SavedBackupMetadata> = withContext(Dispatchers.IO) {
        runCatching {
            ensureBackupDir()
            val encoded = BackupCodec.encodeBackup(envelope)
            val file = uniqueBackupFile(BackupCodec.buildSuggestedFileName(envelope.backupName, envelope.createdAtEpochMs))
            file.writeText(encoded, StandardCharsets.UTF_8)
            SavedBackupMetadata(
                fileName = file.name,
                backupId = envelope.backupId,
                backupName = envelope.backupName,
                createdAtEpochMs = envelope.createdAtEpochMs,
                appVersionName = envelope.appVersionName,
                schemaVersion = envelope.schemaVersion,
                sizeBytes = file.length(),
                includedSections = envelope.includedSections,
                isValid = true
            )
        }
    }

    open suspend fun restoreBackup(envelope: BackupEnvelope): Result<Int> {
        val recheck = BackupCodec.validateAndDecodeBackup(BackupCodec.encodeBackup(envelope))
        if (recheck is BackupValidationResult.Invalid) {
            return Result.failure(IllegalStateException("Restore blocked: ${recheck.reason}"))
        }
        return preferencesRepository.restoreBackupPayload(
            payload = envelope.payload,
            sections = envelope.includedSections.toSet()
        )
    }

    private fun ensureBackupDir() {
        if (!backupDir.exists()) {
            backupDir.mkdirs()
        }
    }

    private fun uniqueBackupFile(preferredName: String): File {
        var candidate = File(backupDir, preferredName)
        var counter = 1
        while (candidate.exists()) {
            val stem = preferredName.removeSuffix(".json")
            candidate = File(backupDir, "${stem}_$counter.json")
            counter++
        }
        return candidate
    }

    companion object {
        const val BACKUP_DIR_NAME = "autodeck_backups"
    }
}
