package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.updates.SystemUpdateCentreScreenContent
import com.example.updates.CheckStatus
import com.example.updates.ImportedUpdatePackage
import com.example.updates.InstalledVersionInfo
import com.example.updates.ManifestValidationResult
import com.example.updates.RemoteUpdateManifest
import com.example.updates.SystemUpdateUiState
import com.example.updates.UpdateCompatibilityEvaluator
import com.example.updates.UpdateHistoryEntry
import com.example.updates.UpdateManifestCodec
import com.example.updates.UpdateSourceKind
import com.example.updates.UpdateStage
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1024dp-h600dp-land")
class SystemUpdateCentreTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val validSha = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
    private val otherSha = "fedcba9876543210fedcba9876543210fedcba9876543210fedcba9876543210"
    private val certSha = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"
    private val otherCertSha = "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb"

    private val installed = InstalledVersionInfo(
        packageName = "com.aistudio.autodeck.vnkxqr",
        versionName = "1.0",
        versionCode = 1L,
        minSdkVersion = 24,
        targetSdkVersion = 36,
        signingCertSha256 = certSha,
        androidRelease = "10",
        androidSdkInt = 29,
        deviceModel = "Hyundai Creta Head Unit",
        supportedAbis = listOf("arm64-v8a", "armeabi-v7a")
    )

    private fun sampleApk(
        pkg: String = installed.packageName,
        versionName: String = "1.2",
        versionCode: Long = 3L,
        minSdk: Int = 24,
        sha: String = validSha,
        expectedSha: String? = validSha,
        cert: String? = certSha,
        abis: List<String> = listOf("arm64-v8a"),
        validZip: Boolean = true,
        hasManifest: Boolean = true
    ) = ImportedUpdatePackage(
        displayName = "AutoDeck-1.2.apk",
        sourceUriString = "content://usb/AutoDeck-1.2.apk",
        stagedFilePath = "/cache/verified_update.apk",
        fileSizeBytes = 24L * 1024L * 1024L,
        sha256Hex = sha,
        expectedSha256Hex = expectedSha,
        hasValidZipHeader = validZip,
        containsAndroidManifest = hasManifest,
        archivePackageName = pkg,
        archiveAppLabel = "AutoDeck",
        archiveVersionName = versionName,
        archiveVersionCode = versionCode,
        archiveMinSdk = minSdk,
        archiveTargetSdk = 36,
        archiveSigningCertSha256 = cert,
        archiveNativeAbis = abis,
        importedAtEpochMs = 1700000000000L
    )

    @Test
    fun manifestUrlValidator_enforcesHttpsWithoutCredentials() {
        assertNotNull(UpdateManifestCodec.validateHttpsUrlStrict("https://updates.example.com/autodeck.json"))
        assertNull(UpdateManifestCodec.validateHttpsUrlStrict("http://updates.example.com/autodeck.json"))
        assertNull(UpdateManifestCodec.validateHttpsUrlStrict("https://user:pass@updates.example.com/autodeck.json"))
        assertNull(UpdateManifestCodec.validateHttpsUrlStrict("ftp://updates.example.com/autodeck.json"))
        assertNull(UpdateManifestCodec.validateHttpsUrlStrict("   "))
    }

    @Test
    fun manifestParser_validatesSchemaChecksumAndHttpsDownloadUrl() {
        val goodJson = """
            {
              "versionName": "1.2.0",
              "versionCode": 3,
              "releasedAt": "2026-12-20",
              "packageName": "com.aistudio.autodeck.vnkxqr",
              "minSdkVersion": 24,
              "sha256": "$validSha",
              "fileSizeBytes": 25165824,
              "downloadPageUrl": "https://updates.example.com/releases/1.2.0",
              "preservesSettings": true,
              "minimumCompatibleVersionCode": 1,
              "releaseNotes": ["Improved USB stability", "Added offline verification"]
            }
        """.trimIndent()
        val parsed = UpdateManifestCodec.parseManifest(goodJson, "https://updates.example.com/manifest.json")
        assertTrue(parsed is ManifestValidationResult.Valid)
        val manifest = (parsed as ManifestValidationResult.Valid).manifest
        assertEquals("1.2.0", manifest.versionName)
        assertEquals(3L, manifest.versionCode)
        assertEquals(2, manifest.releaseNotes.size)

        // Reject http download URL
        val httpDownload = goodJson.replace("https://updates.example.com/releases", "http://updates.example.com/releases")
        assertTrue(UpdateManifestCodec.parseManifest(httpDownload) is ManifestValidationResult.Invalid)

        // Reject bad checksum
        val badSha = goodJson.replace(validSha, "not-a-sha256")
        assertTrue(UpdateManifestCodec.parseManifest(badSha) is ManifestValidationResult.Invalid)

        // Reject missing versionCode
        val badCode = goodJson.replace("\"versionCode\": 3,", "")
        assertTrue(UpdateManifestCodec.parseManifest(badCode) is ManifestValidationResult.Invalid)
    }

    @Test
    fun compatibilityEvaluator_passesValidUpgrade_andBlocksUnsafePackages() {
        val manifest = RemoteUpdateManifest(
            versionName = "1.2",
            versionCode = 3L,
            releasedAt = "2026-12-20",
            packageName = installed.packageName,
            minSdkVersion = 24,
            sha256Hex = validSha,
            fileSizeBytes = 24L * 1024L * 1024L,
            releaseNotes = listOf("Stability fix"),
            preservesSettings = true,
            minimumCompatibleVersionCode = 1L
        )

        // 1. Valid upgrade
        val ok = UpdateCompatibilityEvaluator.evaluateImportedPackage(installed, sampleApk(), manifest)
        assertTrue(ok.overallCompatible)
        assertTrue(ok.canSafelyUpgrade)
        assertTrue(ok.isUpgrade)

        // 2. Checksum mismatch
        val badSha = UpdateCompatibilityEvaluator.evaluateImportedPackage(installed, sampleApk(sha = otherSha), manifest)
        assertFalse(badSha.overallCompatible)
        assertEquals(CheckStatus.FAIL, badSha.items.first { it.id == "sha256" }.status)

        // 3. Package name mismatch
        val badPkg = UpdateCompatibilityEvaluator.evaluateImportedPackage(installed, sampleApk(pkg = "com.other.app"), manifest)
        assertFalse(badPkg.overallCompatible)
        assertEquals(CheckStatus.FAIL, badPkg.items.first { it.id == "package_id" }.status)

        // 4. Signing cert mismatch
        val badCert = UpdateCompatibilityEvaluator.evaluateImportedPackage(installed, sampleApk(cert = otherCertSha), manifest)
        assertFalse(badCert.overallCompatible)
        assertFalse(badCert.canSafelyUpgrade)
        assertEquals(CheckStatus.FAIL, badCert.items.first { it.id == "signing_cert" }.status)

        // 5. Downgrade blocked
        val downgrade = UpdateCompatibilityEvaluator.evaluateImportedPackage(
            installed.copy(versionCode = 5L, versionName = "2.0"),
            sampleApk(versionCode = 3L, versionName = "1.2"),
            manifest
        )
        assertFalse(downgrade.overallCompatible)
        assertTrue(downgrade.isDowngrade)
        assertEquals(CheckStatus.FAIL, downgrade.items.first { it.id == "version_order" }.status)

        // 6. minSdk too high
        val badSdk = UpdateCompatibilityEvaluator.evaluateImportedPackage(installed, sampleApk(minSdk = 33), manifest)
        assertFalse(badSdk.overallCompatible)
        assertEquals(CheckStatus.FAIL, badSdk.items.first { it.id == "android_sdk" }.status)

        // 7. ABI mismatch
        val badAbi = UpdateCompatibilityEvaluator.evaluateImportedPackage(installed, sampleApk(abis = listOf("x86_64")), manifest)
        assertFalse(badAbi.overallCompatible)
        assertEquals(CheckStatus.FAIL, badAbi.items.first { it.id == "abi_compat" }.status)

        // 8. Missing expected SHA -> warning (honest, never falsely verified)
        val noExpected = UpdateCompatibilityEvaluator.evaluateImportedPackage(installed, sampleApk(expectedSha = null), null)
        assertTrue(noExpected.overallCompatible)
        assertEquals(CheckStatus.WARNING, noExpected.items.first { it.id == "sha256" }.status)
    }

    @Test
    fun historyCodec_roundTripsCleanly() {
        val entries = listOf(
            UpdateHistoryEntry(
                id = "1",
                timestampEpochMs = 1700000000000L,
                source = UpdateSourceKind.USB_PACKAGE,
                versionLabel = "v1.2 (3)",
                outcome = "Verified",
                summary = "All checks passed."
            )
        )
        val encoded = UpdateManifestCodec.encodeHistory(entries)
        val decoded = UpdateManifestCodec.decodeHistory(encoded)
        assertEquals(entries, decoded)
    }

    @Test
    fun screen_displaysInstalledVersion_usbOfflineActions_compatibilityAndManualGuide() {
        val manifest = RemoteUpdateManifest(
            versionName = "1.2",
            versionCode = 3L,
            releasedAt = "2026-12-20",
            packageName = installed.packageName,
            minSdkVersion = 24,
            sha256Hex = validSha,
            fileSizeBytes = 24L * 1024L * 1024L,
            releaseNotes = listOf("Improved USB audio resume", "Faster boot dashboard"),
            downloadPageUrl = "https://updates.example.com/release-1.2"
        )
        val pkg = sampleApk()
        val report = UpdateCompatibilityEvaluator.evaluateImportedPackage(installed, pkg, manifest)

        var usbImportClicks = 0
        var backupClicks = 0
        var manualGuideClicks = 0

        val state = SystemUpdateUiState(
            installed = installed,
            stage = UpdateStage.READY_FOR_MANUAL_INSTALL,
            progressFraction = 1f,
            statusTitle = "Package verified — ready for manual install",
            statusDetail = "v1.2 (3) passed integrity & compatibility checks.",
            isOnline = false,
            networkTransportLabel = "Offline",
            removableUsbCount = 1,
            removableUsbLabels = listOf("SanDisk USB"),
            remoteManifest = manifest,
            importedPackage = pkg,
            compatibilityReport = report,
            releaseNotes = manifest.releaseNotes,
            lastBackupLabel = "Pre-Update v1.0",
            history = listOf(
                UpdateHistoryEntry(
                    id = "h1",
                    timestampEpochMs = 1700000000000L,
                    source = UpdateSourceKind.USB_PACKAGE,
                    versionLabel = "v1.2 (3)",
                    outcome = "Verified",
                    summary = "Integrity & compatibility passed."
                )
            )
        )

        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                Box(modifier = Modifier.size(width = 1024.dp, height = 600.dp)) {
                    SystemUpdateCentreScreenContent(
                        uiState = state,
                        onRefresh = {},
                        onCheckOnline = {},
                        onConfigureEndpoint = {},
                        onSaveEndpoint = {},
                        onDismissEndpointDialog = {},
                        onImportApkFromUsb = { usbImportClicks++ },
                        onImportManifestFromUsb = {},
                        onCreatePreUpdateBackup = { backupClicks++ },
                        onOpenBackupCentre = {},
                        onClearStagedPackage = {},
                        onShowManualInstallGuide = { manualGuideClicks++ },
                        onDismissManualInstallGuide = {},
                        onOpenAppInfo = {},
                        onOpenUnknownAppsSettings = {},
                        onOpenDownloadPage = {},
                        onDismissError = {},
                        onDismissNotice = {},
                        onBack = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("system_update_centre_screen").assertIsDisplayed()
        composeRule.onNodeWithText("AutoDeck v1.0").assertIsDisplayed()
        composeRule.onNodeWithText("Build 1").assertIsDisplayed()
        composeRule.onNodeWithTag("update_network_status_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("update_open_manual_install_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("update_import_usb_apk_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("update_backup_settings_button").performScrollTo().assertIsDisplayed().performClick()

        assertEquals(1, usbImportClicks)
        assertEquals(1, backupClicks)
        assertEquals(1, manualGuideClicks)
    }

    @Test
    fun endpointConfigDialog_rejectsInsecureHttp_andSavesHttps() {
        var savedUrl: String? = null
        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                Box(modifier = Modifier.size(width = 1024.dp, height = 600.dp)) {
                    SystemUpdateCentreScreenContent(
                        uiState = SystemUpdateUiState(
                            installed = installed,
                            showEndpointConfigDialog = true
                        ),
                        onRefresh = {},
                        onCheckOnline = {},
                        onConfigureEndpoint = {},
                        onSaveEndpoint = { savedUrl = it },
                        onDismissEndpointDialog = {},
                        onImportApkFromUsb = {},
                        onImportManifestFromUsb = {},
                        onCreatePreUpdateBackup = {},
                        onOpenBackupCentre = {},
                        onClearStagedPackage = {},
                        onShowManualInstallGuide = {},
                        onDismissManualInstallGuide = {},
                        onOpenAppInfo = {},
                        onOpenUnknownAppsSettings = {},
                        onOpenDownloadPage = {},
                        onDismissError = {},
                        onDismissNotice = {},
                        onBack = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("update_endpoint_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("update_endpoint_url_input")
            .performTextReplacement("http://insecure.example.com/update.json")
        composeRule.onNodeWithTag("update_endpoint_save_button").assertIsNotEnabled()

        composeRule.onNodeWithTag("update_endpoint_url_input")
            .performTextReplacement("https://updates.example.com/update.json")
        composeRule.onNodeWithTag("update_endpoint_save_button").assertIsEnabled().performClick()
        assertEquals("https://updates.example.com/update.json", savedUrl)
    }

    @Test
    fun failedUpdateAndManualInstallDialog_displaySafeRecoveryAndInstructions() {
        var cleared = false
        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                Box(modifier = Modifier.size(width = 1024.dp, height = 600.dp)) {
                    SystemUpdateCentreScreenContent(
                        uiState = SystemUpdateUiState(
                            installed = installed,
                            stage = UpdateStage.FAILED,
                            importedPackage = sampleApk(cert = otherCertSha),
                            statusTitle = "Update package blocked safely",
                            statusDetail = "Signature mismatch detected.",
                            errorTitle = "Package Verification Failed",
                            errorDetail = "Signing key does not match installed AutoDeck.",
                            recoveryHint = "Your installed AutoDeck app and all user settings remain untouched.",
                            showManualInstallDialog = true
                        ),
                        onRefresh = {},
                        onCheckOnline = {},
                        onConfigureEndpoint = {},
                        onSaveEndpoint = {},
                        onDismissEndpointDialog = {},
                        onImportApkFromUsb = {},
                        onImportManifestFromUsb = {},
                        onCreatePreUpdateBackup = {},
                        onOpenBackupCentre = {},
                        onClearStagedPackage = { cleared = true },
                        onShowManualInstallGuide = {},
                        onDismissManualInstallGuide = {},
                        onOpenAppInfo = {},
                        onOpenUnknownAppsSettings = {},
                        onOpenDownloadPage = {},
                        onDismissError = {},
                        onDismissNotice = {},
                        onBack = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("manual_install_guide_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Manual Installation Guide").assertIsDisplayed()
        composeRule.onNodeWithText("Park safely & back up settings").assertIsDisplayed()
        composeRule.onNodeWithTag("manual_install_open_settings_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("manual_install_open_backup_button").performScrollTo().assertIsDisplayed()
        assertFalse(cleared)
    }
}
