package com.example.ui.maps

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.maps.AutoDeckMapsUiState
import com.example.maps.InstalledMapPackage
import com.example.maps.MaharashtraRegionSpec
import com.example.maps.MapPackageManifestParser
import com.example.maps.PackageInstallOutcome
import com.example.maps.RegionalCatalogEntry
import com.example.ui.theme.LocalAutoDeckTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OfflineMapsManagerSheet(
    uiState: AutoDeckMapsUiState,
    onDismiss: () -> Unit,
    onRefreshEnvironment: () -> Unit,
    onImportUsbZipClick: () -> Unit,
    onImportUsbFolderClick: (volumeId: String?) -> Unit,
    onStartDownload: (entry: RegionalCatalogEntry, customUrl: String) -> Unit,
    onCancelInstallOrDownload: () -> Unit,
    onClearResumeState: (packageId: String) -> Unit,
    onDismissOutcome: () -> Unit,
    onActivatePackage: (packageId: String) -> Unit,
    onDeletePackage: (packageId: String) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val customArchiveUrls = remember { mutableStateMapOf<String, String>() }
    var attributionPackage by remember { mutableStateOf<InstalledMapPackage?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.backgroundBottom.copy(alpha = 0.72f))
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.navigationBars))
                .padding(18.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 920.dp)
                    .fillMaxWidth()
                    .fillMaxHeight(0.94f)
                    .testTag("offline_maps_manager_sheet"),
                shape = RoundedCornerShape(22.dp),
                color = palette.panelMid,
                border = BorderStroke(1.dp, palette.borderSubtle)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.panelTop)
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Offline Maps Manager",
                                style = MaterialTheme.typography.titleLarge,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Private Storage Available: ${MapPackageManifestParser.formatBytes(uiState.availableStorageBytes)} • Target: Hyundai Creta Offline Nav",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IconButton(
                                onClick = onRefreshEnvironment,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("maps_manager_refresh_button")
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaNavGlyphs.refresh(),
                                    contentDescription = "Refresh USB Drives and Storage",
                                    tint = palette.iconPrimary
                                )
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("maps_manager_close_button")
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaNavGlyphs.close(),
                                    contentDescription = "Close Offline Maps Manager",
                                    tint = palette.iconPrimary
                                )
                            }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Active install/download progress banner
                        uiState.installProgress?.let { progress ->
                            item {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = palette.panelElevated,
                                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.5f)),
                                    modifier = Modifier.testTag("maps_install_progress_card")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${progress.packageLabel} • ${progress.stage.label}",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = palette.textPrimary,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            if (progress.canCancel) {
                                                TextButton(
                                                    onClick = onCancelInstallOrDownload,
                                                    modifier = Modifier.minimumInteractiveComponentSize()
                                                ) {
                                                    Text("Cancel", color = palette.errorCoral)
                                                }
                                            }
                                        }
                                        LinearProgressIndicator(
                                            progress = { progress.progressFraction.coerceIn(0f, 1f) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(8.dp)
                                                .clip(RoundedCornerShape(4.dp)),
                                            color = palette.accent,
                                            trackColor = palette.sliderTrackBg
                                        )
                                        Text(
                                            text = progress.detail,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textSecondary
                                        )
                                    }
                                }
                            }
                        }

                        // Last install outcome notice
                        uiState.lastInstallOutcome?.let { outcome ->
                            item {
                                val isOk = outcome is PackageInstallOutcome.Success
                                val isCancel = outcome is PackageInstallOutcome.Cancelled
                                val borderColor = when {
                                    isOk -> palette.statusGreen
                                    isCancel -> palette.warningAmber
                                    else -> palette.errorCoral
                                }
                                val title = when (outcome) {
                                    is PackageInstallOutcome.Success ->
                                        "Installed: ${outcome.installedPackage.manifest.regionName} (v${outcome.installedPackage.manifest.version})"
                                    is PackageInstallOutcome.Cancelled -> outcome.reason
                                    is PackageInstallOutcome.Failed -> outcome.title
                                }
                                val detail = when (outcome) {
                                    is PackageInstallOutcome.Success ->
                                        "Verified ${outcome.installedPackage.manifest.files.size} file checksums and activated offline storage (${MapPackageManifestParser.formatBytes(outcome.installedPackage.installedSizeBytes)}). You may unplug the USB drive."
                                    is PackageInstallOutcome.Cancelled -> "Partial download preserved if resumable."
                                    is PackageInstallOutcome.Failed -> outcome.reason
                                }
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = palette.panelElevated,
                                    border = BorderStroke(1.dp, borderColor.copy(alpha = 0.65f))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isOk) AutoDeckKiaNavGlyphs.checkCircle() else AutoDeckKiaNavGlyphs.warning(),
                                            contentDescription = null,
                                            tint = borderColor
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = palette.textPrimary,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = detail,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.textSecondary
                                            )
                                        }
                                        TextButton(
                                            onClick = onDismissOutcome,
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Text("Dismiss", color = palette.accent)
                                        }
                                    }
                                }
                            }
                        }

                        // Section 1: USB Pendrive Import (Primary Head-Unit Workflow)
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = palette.panelElevated,
                                border = BorderStroke(1.dp, palette.borderSubtle)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = AutoDeckKiaVehicleMediaGlyphs.usb(),
                                            contentDescription = null,
                                            tint = palette.accent
                                        )
                                        Text(
                                            text = "USB Pendrive Import (Offline Head-Unit Transfer)",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = palette.textPrimary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    Text(
                                        text = "Copies regional map packages from USB pendrive into AutoDeck private internal storage with SHA-256 verification. Once installed, maps run 100% offline with the USB unplugged.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary
                                    )

                                    if (uiState.usbVolumes.isNotEmpty()) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            uiState.usbVolumes.forEach { vol ->
                                                OutlinedButton(
                                                    onClick = { onImportUsbFolderClick(vol.id) },
                                                    modifier = Modifier.height(48.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = AutoDeckKiaVehicleMediaGlyphs.storage(),
                                                        contentDescription = null,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(Modifier.width(8.dp))
                                                    Text("Browse ${vol.label}")
                                                }
                                            }
                                        }
                                    } else {
                                        Text(
                                            text = "No mounted USB storage volume detected directly. Connect a FAT32/exFAT pendrive or use Android Storage Access Framework below.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.warningAmber
                                        )
                                    }

                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = onImportUsbZipClick,
                                            enabled = uiState.installProgress == null,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = palette.accent,
                                                contentColor = palette.onAccent
                                            ),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("maps_import_usb_zip_button")
                                        ) {
                                            Icon(
                                                imageVector = AutoDeckKiaVehicleMediaGlyphs.folder(),
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text("Import .zip Map Package")
                                        }
                                        OutlinedButton(
                                            onClick = { onImportUsbFolderClick(uiState.usbVolumes.firstOrNull()?.id) },
                                            enabled = uiState.installProgress == null,
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("maps_import_usb_folder_button")
                                        ) {
                                            Text("Import Extracted Folder")
                                        }
                                    }
                                }
                            }
                        }

                        // Section 2: Installed Offline Map Packages
                        item {
                            Text(
                                text = "Installed Offline Map Packages (${uiState.installedPackages.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        if (uiState.installedPackages.isEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = palette.panelTop,
                                    border = BorderStroke(1.dp, palette.borderSubtle),
                                    modifier = Modifier.testTag("maps_no_installed_packages_banner")
                                ) {
                                    Text(
                                        text = "No regional offline map package is installed yet. Expected Maharashtra package: '${MaharashtraRegionSpec.PACKAGE_ID}' containing manifest.json, map.mbtiles/pmtiles, places.sqlite, routing/, and attribution.txt.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            }
                        } else {
                            items(uiState.installedPackages, key = { it.manifest.packageId }) { pkg ->
                                InstalledPackageCard(
                                    pkg = pkg,
                                    onActivate = { onActivatePackage(pkg.manifest.packageId) },
                                    onDelete = { onDeletePackage(pkg.manifest.packageId) },
                                    onShowAttribution = { attributionPackage = pkg }
                                )
                            }
                        }

                        // Section 3: In-App Resumable Download Foundation
                        item {
                            Text(
                                text = "Regional Catalog & In-App Download (Requires Wi-Fi / Hotspot)",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        items(uiState.regionalCatalog, key = { it.packageId }) { entry ->
                            val resumeBytes = uiState.resumableDownloadBytes[entry.packageId] ?: 0L
                            val entryUrl = customArchiveUrls[entry.packageId].orEmpty()
                            val isPrimaryMh = entry.packageId == MaharashtraRegionSpec.PACKAGE_ID
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = palette.panelElevated,
                                border = BorderStroke(
                                    1.dp,
                                    if (isPrimaryMh) palette.accent.copy(alpha = 0.45f) else palette.borderSubtle
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = entry.regionName,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = palette.textPrimary,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "ID: ${entry.packageId} • ${entry.estimatedSizeLabel}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.textSecondary
                                            )
                                            Text(
                                                text = entry.description,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.textSecondary
                                            )
                                        }
                                        if (!uiState.isOnlineNetworkAvailable) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(palette.warningAmber.copy(alpha = 0.16f))
                                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = AutoDeckKiaVehicleMediaGlyphs.wifi(connected = false),
                                                    contentDescription = null,
                                                    tint = palette.warningAmber,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = "Offline",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.warningAmber,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                    }

                                    Text(
                                        text = if (entry.expectedArchiveUrl == null) {
                                            "No public AutoDeck CDN mirror is preconfigured in this offline build. Enter an HTTPS package archive URL when connected to home Wi-Fi/phone hotspot, or import the .zip via USB pendrive above."
                                        } else {
                                            "Resumable HTTPS package download with automatic SHA-256 verification."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary
                                    )

                                    OutlinedTextField(
                                        value = entryUrl,
                                        onValueChange = { customArchiveUrls[entry.packageId] = it },
                                        singleLine = true,
                                        label = { Text("Package Archive HTTPS URL (.zip)") },
                                        placeholder = { Text("https://example.org/${entry.packageId}_v1.zip") },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag(
                                                if (isPrimaryMh) "maps_download_url_input"
                                                else "maps_download_url_input_${entry.packageId}"
                                            )
                                    )

                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = { onStartDownload(entry, entryUrl) },
                                            enabled = uiState.installProgress == null &&
                                                (entryUrl.isNotBlank() || !entry.expectedArchiveUrl.isNullOrBlank()),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag(
                                                    if (isPrimaryMh) "maps_start_download_button"
                                                    else "maps_start_download_button_${entry.packageId}"
                                                )
                                        ) {
                                            Icon(
                                                imageVector = AutoDeckKiaNavGlyphs.download(),
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                if (resumeBytes > 0L) {
                                                    "Resume (${MapPackageManifestParser.formatBytes(resumeBytes)})"
                                                } else {
                                                    "Download Package"
                                                }
                                            )
                                        }
                                        if (resumeBytes > 0L) {
                                            OutlinedButton(
                                                onClick = { onClearResumeState(entry.packageId) },
                                                modifier = Modifier.height(48.dp)
                                            ) {
                                                Text("Discard Partial")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    attributionPackage?.let { pkg ->
        AlertDialog(
            onDismissRequest = { attributionPackage = null },
            title = { Text("${pkg.manifest.regionName} Attribution & Manifest") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Package ID: ${pkg.manifest.packageId}\nVersion: ${pkg.manifest.version}\nFormat: ${pkg.manifest.tileFormat.name}\nFiles Checksummed: ${pkg.manifest.files.size}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = pkg.manifest.attributionText.ifBlank { "OpenStreetMap contributors / regional data attribution." },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { attributionPackage = null }) {
                    Text("Close")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InstalledPackageCard(
    pkg: InstalledMapPackage,
    onActivate: () -> Unit,
    onDelete: () -> Unit,
    onShowAttribution: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.panelElevated,
        border = BorderStroke(
            1.2.dp,
            if (pkg.isActive) palette.accent else palette.borderSubtle
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${pkg.manifest.regionName} (v${pkg.manifest.version})",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${MapPackageManifestParser.formatBytes(pkg.installedSizeBytes)} • ${pkg.manifest.tileFormat.name} • ${pkg.sourceType.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
                if (pkg.isActive) {
                    Text(
                        text = "ACTIVE",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.onAccent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.statusGreen)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                } else {
                    OutlinedButton(
                        onClick = onActivate,
                        enabled = pkg.integrity.isValid,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Activate")
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ReadinessBadge("Tiles", pkg.integrity.hasTiles)
                ReadinessBadge("Places DB", pkg.integrity.hasPlacesDatabase)
                ReadinessBadge("Routing Graph", pkg.integrity.hasRoutingGraph)
                ReadinessBadge("Attribution", pkg.integrity.hasAttribution)
            }

            if (pkg.integrity.issues.isNotEmpty()) {
                Text(
                    text = pkg.integrity.issues.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.warningAmber
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onShowAttribution,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.info(),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Attribution")
                }
                Spacer(Modifier.width(8.dp))
                TextButton(
                    onClick = onDelete,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.delete(),
                        contentDescription = null,
                        tint = palette.errorCoral,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Delete", color = palette.errorCoral)
                }
            }
        }
    }
}

@Composable
private fun ReadinessBadge(label: String, ready: Boolean) {
    val palette = LocalAutoDeckTheme.current
    val color = if (ready) palette.statusGreen else palette.warningAmber
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = if (ready) "✓ $label" else "• Missing $label",
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.Medium
        )
    }
}
