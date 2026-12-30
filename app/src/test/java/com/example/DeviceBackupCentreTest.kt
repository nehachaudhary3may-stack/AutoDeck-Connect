package com.example

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.backup.BackupCodec
import com.example.backup.BackupEnvelope
import com.example.backup.BackupSection
import com.example.backup.BackupValidationResult
import com.example.backup.DeviceBackupController
import com.example.backup.DeviceBackupRepository
import com.example.backup.DeviceBackupUiState
import com.example.backup.SavedBackupMetadata
import com.example.ui.backup.DeviceBackupCentreScreenContent
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.charset.StandardCharsets

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class DeviceBackupCentreTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    companion object {
        private fun samplePayload(sections: List<BackupSection> = BackupSection.entries): JSONObject {
            val obj = JSONObject()
            sections.forEach { section ->
                obj.put(
                    section.key,
                    JSONObject().put("sample_key_${section.key}", "sample_value_${section.key}")
                )
            }
            return obj
        }
    }

    private class FakeBackupRepository(
        context: Context,
        private val importResult: BackupValidationResult? = null
    ) : DeviceBackupRepository(context) {
        var restoreCalls = 0
        var lastRestoredEnvelope: BackupEnvelope? = null
        private val mockVault = linkedMapOf<String, BackupEnvelope>()

        override fun getAppVersionName(): String = "2.4.0"

        override suspend fun createBackup(
            backupName: String,
            sections: Set<BackupSection>
        ): Result<SavedBackupMetadata> {
            val now = System.currentTimeMillis()
            val env = BackupCodec.createEnvelope(
                backupName = backupName,
                appVersionName = getAppVersionName(),
                deviceModel = "Creta Head Unit",
                payload = samplePayload(sections.toList()),
                includedSections = sections.toList(),
                createdAtEpochMs = now
            )
            val fileName = BackupCodec.buildSuggestedFileName(env.backupName, now)
            mockVault[fileName] = env
            return Result.success(
                SavedBackupMetadata(
                    fileName = fileName,
                    backupId = env.backupId,
                    backupName = env.backupName,
                    createdAtEpochMs = env.createdAtEpochMs,
                    appVersionName = env.appVersionName,
                    schemaVersion = env.schemaVersion,
                    sizeBytes = 512L,
                    includedSections = env.includedSections,
                    isValid = true
                )
            )
        }

        override suspend fun listSavedBackups(): List<SavedBackupMetadata> =
            mockVault.entries.map { (fileName, env) ->
                SavedBackupMetadata(
                    fileName = fileName,
                    backupId = env.backupId,
                    backupName = env.backupName,
                    createdAtEpochMs = env.createdAtEpochMs,
                    appVersionName = env.appVersionName,
                    schemaVersion = env.schemaVersion,
                    sizeBytes = 512L,
                    includedSections = env.includedSections,
                    isValid = true
                )
            }.sortedByDescending { it.createdAtEpochMs }

        override suspend fun readAndValidateSavedBackup(fileName: String): BackupValidationResult {
            val env = mockVault[fileName]
                ?: return BackupValidationResult.Invalid("Backup file missing.")
            return BackupValidationResult.Valid(env)
        }

        override suspend fun deleteSavedBackup(fileName: String): Boolean =
            mockVault.remove(fileName) != null

        override suspend fun importAndValidateFromUri(sourceUri: Uri): BackupValidationResult =
            importResult ?: BackupValidationResult.Invalid("Corrupted import payload.")

        override suspend fun saveValidatedEnvelope(envelope: BackupEnvelope): Result<SavedBackupMetadata> {
            val fileName = BackupCodec.buildSuggestedFileName(envelope.backupName, envelope.createdAtEpochMs)
            mockVault[fileName] = envelope
            return Result.success(
                SavedBackupMetadata(
                    fileName = fileName,
                    backupId = envelope.backupId,
                    backupName = envelope.backupName,
                    createdAtEpochMs = envelope.createdAtEpochMs,
                    appVersionName = envelope.appVersionName,
                    schemaVersion = envelope.schemaVersion,
                    sizeBytes = 512L,
                    includedSections = envelope.includedSections,
                    isValid = true
                )
            )
        }

        override suspend fun restoreBackup(envelope: BackupEnvelope): Result<Int> {
            restoreCalls++
            lastRestoredEnvelope = envelope
            return Result.success(envelope.includedSections.size * 3)
        }
    }

    @Test
    fun backupCodecRoundTripPreservesAllSectionsAndMetadata() {
        val payload = samplePayload()
        val envelope = BackupCodec.createEnvelope(
            backupName = "Creta Highway Setup",
            appVersionName = "2.4.0",
            deviceModel = "Hyundai Creta E",
            payload = payload,
            includedSections = BackupSection.entries,
            createdAtEpochMs = 1_735_000_000_000L
        )
        val encoded = BackupCodec.encodeBackup(envelope)
        val decoded = BackupCodec.validateAndDecodeBackup(encoded)

        assertTrue(decoded is BackupValidationResult.Valid)
        val valid = (decoded as BackupValidationResult.Valid).envelope
        assertEquals("Creta Highway Setup", valid.backupName)
        assertEquals(BackupCodec.CURRENT_SCHEMA_VERSION, valid.schemaVersion)
        assertEquals("2.4.0", valid.appVersionName)
        assertEquals(BackupSection.entries.size, valid.includedSections.size)
        assertEquals(envelope.payloadSha256, valid.payloadSha256)
    }

    @Test
    fun backupCodecRejectsCorruptedTamperedUnsupportedAndSensitiveBackups() {
        assertTrue(BackupCodec.validateAndDecodeBackup("") is BackupValidationResult.Invalid)
        assertTrue(BackupCodec.validateAndDecodeBackup("{not-json") is BackupValidationResult.Invalid)

        val validEnvelope = BackupCodec.createEnvelope(
            backupName = "Baseline",
            appVersionName = "2.4.0",
            deviceModel = "Creta",
            payload = samplePayload(listOf(BackupSection.THEMES)),
            includedSections = listOf(BackupSection.THEMES),
            createdAtEpochMs = 1_735_000_000_000L
        )
        val validJson = JSONObject(BackupCodec.encodeBackup(validEnvelope))

        val tampered = JSONObject(validJson.toString()).apply {
            getJSONObject("payload").getJSONObject("themes").put("sample_key_themes", "tampered")
        }
        assertTrue(BackupCodec.validateAndDecodeBackup(tampered.toString()) is BackupValidationResult.Invalid)

        val unsupportedVersion = JSONObject(validJson.toString()).apply {
            put("schemaVersion", 99)
        }
        assertTrue(BackupCodec.validateAndDecodeBackup(unsupportedVersion.toString()) is BackupValidationResult.Invalid)

        val missingSections = JSONObject(validJson.toString()).apply {
            put("includedSections", org.json.JSONArray())
        }
        assertTrue(BackupCodec.validateAndDecodeBackup(missingSections.toString()) is BackupValidationResult.Invalid)

        val sensitivePayload = samplePayload(listOf(BackupSection.DRIVER_PROFILES)).apply {
            getJSONObject(BackupSection.DRIVER_PROFILES.key).put("valet_mode_json", "{\"pin\":\"1234\"}")
        }
        val sensitiveEnv = BackupCodec.createEnvelope(
            backupName = "Unsafe",
            appVersionName = "2.4.0",
            deviceModel = "Creta",
            payload = sensitivePayload,
            includedSections = listOf(BackupSection.DRIVER_PROFILES),
            createdAtEpochMs = 1_735_000_000_000L
        )
        assertTrue(
            BackupCodec.validateAndDecodeBackup(BackupCodec.encodeBackup(sensitiveEnv)) is BackupValidationResult.Invalid
        )

        val passwordPayload = samplePayload(listOf(BackupSection.THEMES)).apply {
            getJSONObject(BackupSection.THEMES.key).put("password", "secret")
        }
        val passwordEnv = BackupCodec.createEnvelope(
            backupName = "UnsafePassword",
            appVersionName = "2.4.0",
            deviceModel = "Creta",
            payload = passwordPayload,
            includedSections = listOf(BackupSection.THEMES),
            createdAtEpochMs = 1_735_000_000_000L
        )
        assertTrue(
            BackupCodec.validateAndDecodeBackup(BackupCodec.encodeBackup(passwordEnv)) is BackupValidationResult.Invalid
        )
    }

    @Test
    fun repositoryListsValidAndCorruptedVaultFilesAndBlocksCorruptedRestore() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vaultDir = File(context.filesDir, DeviceBackupRepository.BACKUP_DIR_NAME)
        vaultDir.deleteRecursively()
        vaultDir.mkdirs()

        val validEnv = BackupCodec.createEnvelope(
            backupName = "Day Setup",
            appVersionName = "2.4.0",
            deviceModel = "Creta",
            payload = samplePayload(listOf(BackupSection.CLOCK_PREFERENCES, BackupSection.THEMES)),
            includedSections = listOf(BackupSection.CLOCK_PREFERENCES, BackupSection.THEMES),
            createdAtEpochMs = 1_735_000_000_000L
        )
        File(vaultDir, "valid_backup.json").writeText(BackupCodec.encodeBackup(validEnv), StandardCharsets.UTF_8)
        File(vaultDir, "corrupt_backup.json").writeText("{corrupted-data", StandardCharsets.UTF_8)

        val repo = DeviceBackupRepository(context)
        val listed = repo.listSavedBackups()
        assertEquals(2, listed.size)
        val validItem = listed.first { it.fileName == "valid_backup.json" }
        val corruptItem = listed.first { it.fileName == "corrupt_backup.json" }
        assertTrue(validItem.isValid)
        assertFalse(corruptItem.isValid)
        assertNotNull(corruptItem.validationError)

        val badRestore = repo.restoreBackup(
            validEnv.copy(payload = JSONObject().put("themes", JSONObject().put("tampered", true)))
        )
        assertTrue(badRestore.isFailure)

        assertTrue(repo.deleteSavedBackup("corrupt_backup.json"))
        assertEquals(1, repo.listSavedBackups().size)
    }

    @Test
    fun controllerRejectsCorruptedImportAndRequiresConfirmationBeforeRestoreAndDelete() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val badRepo = FakeBackupRepository(
            context = context,
            importResult = BackupValidationResult.Invalid("Checksum mismatch.")
        )
        val badController = DeviceBackupController(context, badRepo)
        badController.importBackupFromUri(Uri.parse("content://usb/bad.json"))
        assertEquals(0, badRepo.restoreCalls)
        assertNull(badController.uiState.value.pendingRestoreBackup)
        assertTrue(badController.uiState.value.errorMessage?.contains("Checksum mismatch") == true)
        badController.destroy()

        val goodEnv = BackupCodec.createEnvelope(
            backupName = "USB Night Profile",
            appVersionName = "2.4.0",
            deviceModel = "Creta",
            payload = samplePayload(),
            includedSections = BackupSection.entries,
            createdAtEpochMs = 1_735_000_000_000L
        )
        val goodRepo = FakeBackupRepository(
            context = context,
            importResult = BackupValidationResult.Valid(goodEnv)
        )
        val controller = DeviceBackupController(context, goodRepo)
        controller.updateBackupNameDraft("Road Trip")
        controller.createBackup()
        assertEquals(1, controller.uiState.value.savedBackups.size)

        controller.importBackupFromUri(Uri.parse("content://usb/good.json"))
        assertEquals(0, goodRepo.restoreCalls)
        assertEquals("USB Night Profile", controller.uiState.value.pendingRestoreBackup?.backupName)

        controller.cancelRestore()
        assertEquals(0, goodRepo.restoreCalls)
        assertNull(controller.uiState.value.pendingRestoreBackup)

        val savedMeta = controller.uiState.value.savedBackups.first { it.backupName == "USB Night Profile" }
        controller.requestRestoreSavedBackup(savedMeta)
        assertNotNull(controller.uiState.value.pendingRestoreBackup)
        controller.confirmRestore()
        assertEquals(1, goodRepo.restoreCalls)
        assertEquals("USB Night Profile", goodRepo.lastRestoredEnvelope?.backupName)

        controller.requestDeleteBackup(savedMeta)
        assertNotNull(controller.uiState.value.pendingDeleteBackup)
        controller.confirmDeleteBackup()
        assertEquals(1, controller.uiState.value.savedBackups.size)
        controller.destroy()
    }

    @Test
    fun backupCentreScreenShowsAllSectionsCorruptedStateAndRestoreConfirmationDialog() {
        val validMeta = SavedBackupMetadata(
            fileName = "AutoDeck_Day_Setup.json",
            backupId = "id-1",
            backupName = "Day Setup",
            createdAtEpochMs = 1_735_000_000_000L,
            appVersionName = "2.4.0",
            schemaVersion = 1,
            sizeBytes = 2048L,
            includedSections = BackupSection.entries,
            isValid = true
        )
        val corruptMeta = SavedBackupMetadata(
            fileName = "bad_file.json",
            backupId = "",
            backupName = "bad_file",
            createdAtEpochMs = 1_734_900_000_000L,
            appVersionName = "Unknown",
            schemaVersion = 0,
            sizeBytes = 128L,
            includedSections = emptyList(),
            isValid = false,
            validationError = "Backup integrity check failed."
        )
        val envelope = BackupCodec.createEnvelope(
            backupName = "Day Setup",
            appVersionName = "2.4.0",
            deviceModel = "Hyundai Creta E",
            payload = samplePayload(),
            includedSections = BackupSection.entries,
            createdAtEpochMs = 1_735_000_000_000L
        )
        var confirmed = false

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                val state = remember {
                    mutableStateOf(
                        DeviceBackupUiState(
                            savedBackups = listOf(validMeta, corruptMeta),
                            appVersionName = "2.4.0"
                        )
                    )
                }
                DeviceBackupCentreScreenContent(
                    uiState = state.value,
                    onBackupNameChange = { state.value = state.value.copy(backupNameDraft = it) },
                    onToggleSection = {},
                    onCreateBackup = {},
                    onImportBackup = {},
                    onExportBackup = {},
                    onRequestRestore = {
                        state.value = state.value.copy(
                            pendingRestoreBackup = envelope,
                            pendingRestoreSourceLabel = it.fileName
                        )
                    },
                    onConfirmRestore = {
                        confirmed = true
                        state.value = state.value.copy(pendingRestoreBackup = null)
                    },
                    onCancelRestore = { state.value = state.value.copy(pendingRestoreBackup = null) },
                    onRequestDelete = {},
                    onConfirmDelete = {},
                    onCancelDelete = {},
                    onRefresh = {},
                    onDismissError = {},
                    onDismissNotice = {},
                    onBack = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("backup_privacy_notice").assertIsDisplayed()
        BackupSection.entries.forEach { section ->
            composeTestRule.onNodeWithTag("backup_section_${section.key}").assertIsDisplayed()
        }
        composeTestRule.onNodeWithTag("backup_create_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("backup_import_button").assertIsDisplayed()

        composeTestRule.onNodeWithTag("backup_restore_0").assertIsEnabled()
        composeTestRule.onNodeWithTag("backup_export_0").assertIsEnabled()
        composeTestRule.onNodeWithTag("backup_restore_1").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("backup_export_1").assertIsNotEnabled()
        composeTestRule.onNodeWithText("Corrupted").assertIsDisplayed()

        composeTestRule.onNodeWithTag("backup_restore_0").performClick()
        composeTestRule.onNodeWithTag("backup_restore_confirm_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("backup_restore_confirm_button").performClick()
        assertTrue(confirmed)
    }
}
