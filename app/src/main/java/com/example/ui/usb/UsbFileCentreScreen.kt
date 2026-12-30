package com.example.ui.usb

import android.app.Activity
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground
import com.example.usb.UsbConnectionStatus
import com.example.usb.UsbDetectedDevice
import com.example.usb.UsbFileCategory
import com.example.usb.UsbFileCentreClassifier
import com.example.usb.UsbFileCentreController
import com.example.usb.UsbFileCentreUiState
import com.example.usb.UsbFileEntry
import com.example.usb.UsbLinkedRoot
import com.example.usb.UsbRecentMediaItem
import com.example.usb.UsbSortOption
import com.example.usb.UsbStorageInfo

/**
 * Stateful Smart USB Library screen wired to Android's StorageManager, UsbManager, and SAF.
 * Never displays fabricated USB devices or fake files.
 */
@Composable
fun UsbFileCentreScreen(
    onOpenMusicFile: (Uri) -> Unit,
    onOpenVideoFile: (Uri) -> Unit,
    onOpenDocumentCentre: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenMediaCenter: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val controller = remember(context.applicationContext) {
        UsbFileCentreController(context.applicationContext)
    }
    val uiState by controller.uiState.collectAsStateWithLifecycle()
    val previewBitmap by controller.previewBitmap.collectAsStateWithLifecycle()

    DisposableEffect(controller) {
        controller.start()
        onDispose { controller.destroy() }
    }

    val folderTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        controller.onRootSelected(uri)
    }

    val volumeAccessLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            controller.onRootSelected(result.data?.data)
        }
    }

    val singleFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val entry = controller.inspectSingleFile(uri) ?: return@rememberLauncherForActivityResult
        handleFileOpen(
            entry = entry,
            onOpenMusicFile = onOpenMusicFile,
            onOpenVideoFile = onOpenVideoFile,
            controller = controller
        )
    }

    UsbFileCentreScreenContent(
        uiState = uiState,
        previewBitmap = previewBitmap,
        onRefresh = { controller.refresh() },
        onGrantGenericAccess = { folderTreeLauncher.launch(null) },
        onGrantVolumeAccess = { volumeId ->
            runCatching {
                volumeAccessLauncher.launch(controller.createVolumeAccessIntent(volumeId))
            }.onFailure {
                folderTreeLauncher.launch(null)
            }
        },
        onBrowseSingleFile = { singleFileLauncher.launch(arrayOf("*/*")) },
        onSelectRoot = { controller.selectRoot(it) },
        onRequestRemoveRoot = { controller.requestRemoveRoot(it) },
        onConfirmRemoveRoot = { controller.confirmRemoveRoot() },
        onCancelRemoveRoot = { controller.cancelRemoveRoot() },
        onOpenFolder = { controller.openFolder(it) },
        onNavigateUp = { controller.navigateUp() },
        onNavigateBreadcrumb = { controller.navigateToBreadcrumb(it) },
        onSelectCategory = { controller.selectCategory(it) },
        onSelectSortOption = { controller.selectSortOption(it) },
        onOpenRecentMedia = { item ->
            if (!uiState.isRecentItemAvailable(item)) {
                controller.showError("\"${item.name}\" is on a disconnected USB drive. Reconnect the drive to play it.")
            } else {
                handleFileOpen(
                    entry = item.toFileEntry(),
                    onOpenMusicFile = onOpenMusicFile,
                    onOpenVideoFile = onOpenVideoFile,
                    controller = controller
                )
            }
        },
        onClearRecentMedia = { controller.clearRecentMedia() },
        onToggleAutoRefresh = { controller.toggleAutoRefreshOnReconnect(it) },
        onToggleRememberLastFolder = { controller.toggleRememberLastFolder(it) },
        onSearchQueryChange = { controller.updateSearchQuery(it) },
        onOpenFile = { entry ->
            handleFileOpen(
                entry = entry,
                onOpenMusicFile = onOpenMusicFile,
                onOpenVideoFile = onOpenVideoFile,
                controller = controller
            )
        },
        onOpenFileInfo = { entry -> controller.openFileDetails(entry) },
        onPhotoPrev = { controller.navigatePhotoPreview(-1) },
        onPhotoNext = { controller.navigatePhotoPreview(1) },
        onOpenExternal = { entry -> controller.openWithSystemViewer(context, entry) },
        onOpenDocumentCentre = onOpenDocumentCentre,
        onOpenMediaCenter = onOpenMediaCenter,
        onClosePreview = { controller.closePreview() },
        onDismissError = { controller.dismissError() },
        onDismissNotice = { controller.dismissNotice() },
        onBack = {
            if (!controller.navigateUp()) {
                onBack()
            }
        },
        modifier = modifier
    )
}

private fun handleFileOpen(
    entry: UsbFileEntry,
    onOpenMusicFile: (Uri) -> Unit,
    onOpenVideoFile: (Uri) -> Unit,
    controller: UsbFileCentreController
) {
    if (entry.isDirectory) {
        controller.openFolder(entry)
        return
    }
    val uri = runCatching { Uri.parse(entry.uriString) }.getOrNull() ?: return
    controller.recordRecentPlayed(entry)
    when (entry.category) {
        UsbFileCategory.MUSIC -> onOpenMusicFile(uri)
        UsbFileCategory.VIDEO -> onOpenVideoFile(uri)
        UsbFileCategory.PHOTOS -> controller.openPhotoPreview(entry)
        UsbFileCategory.DOCUMENTS -> controller.openDocumentPreview(entry)
        UsbFileCategory.OTHER, UsbFileCategory.ALL -> controller.openFileDetails(entry)
    }
}

@Composable
fun UsbFileCentreScreenContent(
    uiState: UsbFileCentreUiState,
    previewBitmap: android.graphics.Bitmap? = null,
    onRefresh: () -> Unit,
    onGrantGenericAccess: () -> Unit,
    onGrantVolumeAccess: (String) -> Unit,
    onBrowseSingleFile: () -> Unit,
    onSelectRoot: (UsbLinkedRoot) -> Unit,
    onRequestRemoveRoot: (UsbLinkedRoot) -> Unit,
    onConfirmRemoveRoot: () -> Unit,
    onCancelRemoveRoot: () -> Unit,
    onOpenFolder: (UsbFileEntry) -> Unit,
    onNavigateUp: () -> Boolean,
    onNavigateBreadcrumb: (Int) -> Unit,
    onSelectCategory: (UsbFileCategory) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onOpenFile: (UsbFileEntry) -> Unit,
    onPhotoPrev: () -> Unit,
    onPhotoNext: () -> Unit,
    onOpenExternal: (UsbFileEntry) -> Unit,
    onOpenDocumentCentre: () -> Unit,
    onClosePreview: () -> Unit,
    onDismissError: () -> Unit,
    onDismissNotice: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onSelectSortOption: (UsbSortOption) -> Unit = {},
    onOpenRecentMedia: (UsbRecentMediaItem) -> Unit = {},
    onClearRecentMedia: () -> Unit = {},
    onToggleAutoRefresh: (Boolean) -> Unit = {},
    onToggleRememberLastFolder: (Boolean) -> Unit = {},
    onOpenFileInfo: (UsbFileEntry) -> Unit = onOpenFile,
    onOpenMediaCenter: (() -> Unit)? = null
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    BackHandler(onBack = onBack)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .testTag("usb_file_centre_screen")
    ) {
        ThemeDecorativeBackground(palette = palette, intensity = 0.65f)
        val isWide = maxWidth >= 780.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top OEM Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = { playUiClick(); onBack() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("usb_centre_back_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                        contentDescription = stringResource(R.string.cd_back),
                        tint = palette.iconPrimary
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.usb_file_centre_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = uiState.connectionStatus.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusAccentColor(uiState.connectionStatus),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onOpenMediaCenter != null) {
                        OutlinedButton(
                            onClick = { playUiClick(); onOpenMediaCenter() },
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("usb_centre_media_center_button")
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaVehicleMediaGlyphs.musicNote(filled = true),
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.usb_smart_media_center),
                                color = palette.accent,
                                maxLines = 1
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { playUiClick(); onBrowseSingleFile() },
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("usb_centre_single_file_button")
                    ) {
                        Text("Open File", maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = { playUiClick(); onRefresh() },
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("usb_centre_refresh_button")
                    ) {
                        Icon(AutoDeckKiaNavGlyphs.refresh(), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Refresh", maxLines = 1)
                    }

                    Button(
                        onClick = { playUiClick(); onGrantGenericAccess() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("usb_centre_grant_access_button")
                    ) {
                        Icon(AutoDeckKiaVehicleMediaGlyphs.folder(), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Grant Access", maxLines = 1)
                    }
                }
            }

            OemHorizontalAccentDivider()

            // Connection Status / Error / Notice banners
            uiState.errorMessage?.let { err ->
                StatusBanner(
                    icon = AutoDeckKiaNavGlyphs.warning(),
                    message = err,
                    tint = palette.warningAmber,
                    actionLabel = "Dismiss",
                    onAction = onDismissError,
                    testTag = "usb_centre_error_banner"
                )
            }
            uiState.noticeMessage?.let { note ->
                if (uiState.errorMessage == null) {
                    StatusBanner(
                        icon = AutoDeckKiaNavGlyphs.info(),
                        message = note,
                        tint = palette.accent,
                        actionLabel = "OK",
                        onAction = onDismissNotice,
                        testTag = "usb_centre_notice_banner"
                    )
                }
            }

            val devicesPane: @Composable (Modifier) -> Unit = { mod ->
                DevicesAndStoragePane(
                    uiState = uiState,
                    onGrantVolumeAccess = onGrantVolumeAccess,
                    onGrantGenericAccess = onGrantGenericAccess,
                    onSelectRoot = onSelectRoot,
                    onRequestRemoveRoot = onRequestRemoveRoot,
                    onToggleAutoRefresh = onToggleAutoRefresh,
                    onToggleRememberLastFolder = onToggleRememberLastFolder,
                    modifier = mod
                )
            }

            val browserPane: @Composable (Modifier) -> Unit = { mod ->
                FileBrowserPane(
                    uiState = uiState,
                    onSelectCategory = onSelectCategory,
                    onSelectSortOption = onSelectSortOption,
                    onOpenRecentMedia = onOpenRecentMedia,
                    onClearRecentMedia = onClearRecentMedia,
                    onSearchQueryChange = onSearchQueryChange,
                    onNavigateUp = { onNavigateUp() },
                    onNavigateBreadcrumb = onNavigateBreadcrumb,
                    onOpenFolder = onOpenFolder,
                    onOpenFile = onOpenFile,
                    onOpenFileInfo = onOpenFileInfo,
                    onGrantGenericAccess = onGrantGenericAccess,
                    modifier = mod
                )
            }

            if (isWide) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    devicesPane(
                        Modifier
                            .weight(0.32f)
                            .fillMaxHeight()
                    )
                    browserPane(
                        Modifier
                            .weight(0.68f)
                            .fillMaxHeight()
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    devicesPane(
                        Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                    )
                    browserPane(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                }
            }
        }
    }

    // Dialogs
    uiState.activePhotoPreview?.let { photo ->
        val idx = uiState.photoPreviewList.indexOfFirst { it.uriString == photo.uriString }.coerceAtLeast(0)
        UsbPhotoViewerDialog(
            entry = photo,
            bitmap = previewBitmap,
            isLoading = uiState.isPreviewLoading,
            errorMessage = uiState.previewError,
            currentIndex = idx,
            totalCount = uiState.photoPreviewList.size.coerceAtLeast(1),
            onPrevious = onPhotoPrev,
            onNext = onPhotoNext,
            onOpenExternal = { onOpenExternal(photo) },
            onDismiss = onClosePreview
        )
    }

    uiState.activeDocumentPreview?.let { doc ->
        UsbDocumentPreviewDialog(
            entry = doc,
            textPreview = uiState.activeDocumentTextPreview,
            truncated = uiState.activeDocumentTruncated,
            isLoading = uiState.isPreviewLoading,
            errorMessage = uiState.previewError,
            onOpenExternal = { onOpenExternal(doc) },
            onOpenDocumentCentre = onOpenDocumentCentre,
            onDismiss = onClosePreview
        )
    }

    uiState.activeFileDetails?.let { details ->
        UsbFileDetailsDialog(
            entry = details,
            metadata = uiState.activeFileMetadata,
            isMetadataLoading = uiState.isMetadataLoading,
            onOpenExternal = { onOpenExternal(details) },
            onDismiss = onClosePreview
        )
    }

    uiState.pendingRemoveRoot?.let { root ->
        UsbDisconnectConfirmDialog(
            root = root,
            onConfirm = onConfirmRemoveRoot,
            onDismiss = onCancelRemoveRoot
        )
    }
}

@Composable
private fun DevicesAndStoragePane(
    uiState: UsbFileCentreUiState,
    onGrantVolumeAccess: (String) -> Unit,
    onGrantGenericAccess: () -> Unit,
    onSelectRoot: (UsbLinkedRoot) -> Unit,
    onRequestRemoveRoot: (UsbLinkedRoot) -> Unit,
    onToggleAutoRefresh: (Boolean) -> Unit,
    onToggleRememberLastFolder: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier.testTag("usb_devices_pane")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Storage & USB Drives",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )

            // Live status indicator card
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.panelElevated,
                border = BorderStroke(1.dp, statusAccentColor(uiState.connectionStatus).copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("usb_connection_status_card")
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(statusAccentColor(uiState.connectionStatus))
                    )
                    Text(
                        text = uiState.statusMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textPrimary
                    )
                }
            }

            if (uiState.detectedDevices.isEmpty() && uiState.linkedRoots.isEmpty()) {
                Text(
                    text = "No USB storage devices reported by Android yet. Insert a FAT32/exFAT pen drive or grant access to an available folder.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }

            if (uiState.detectedDevices.isNotEmpty()) {
                Text(
                    text = "Detected Volumes (${uiState.detectedDevices.size})",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textSecondary
                )
                uiState.detectedDevices.forEach { device ->
                    DetectedDeviceCard(
                        device = device,
                        onGrantAccess = {
                            if (device.isRawPeripheralOnly) onGrantGenericAccess()
                            else onGrantVolumeAccess(device.id)
                        }
                    )
                }
            }

            if (uiState.linkedRoots.isNotEmpty()) {
                Text(
                    text = "Saved Folders (${uiState.linkedRoots.size})",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textSecondary
                )
                uiState.linkedRoots.forEach { root ->
                    val isActive = uiState.activeRoot?.treeUri == root.treeUri
                    Surface(
                        onClick = { playUiClick(); onSelectRoot(root) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isActive) palette.accentContainer else palette.panelElevated,
                        border = BorderStroke(
                            width = if (isActive) 1.5.dp else 1.dp,
                            color = if (isActive) palette.accent else palette.borderSubtle
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("usb_linked_root_${root.label.lowercase().replace(" ", "_")}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (root.isRemovableUsb) {
                                    AutoDeckKiaVehicleMediaGlyphs.usb()
                                } else {
                                    AutoDeckKiaVehicleMediaGlyphs.folder()
                                },
                                contentDescription = null,
                                tint = if (root.isAvailable) palette.accent else palette.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = root.label,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (root.isAvailable) palette.textPrimary else palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (root.isAvailable) {
                                        if (root.storageInfo.isAvailable) {
                                            "${UsbFileCentreClassifier.formatBytes(root.storageInfo.freeBytes ?: 0L)} free"
                                        } else {
                                            "Connected"
                                        }
                                    } else {
                                        "Disconnected"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (root.isAvailable) palette.textSecondary else palette.warningAmber
                                )
                            }
                            IconButton(
                                onClick = { playUiClick(); onRequestRemoveRoot(root) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaNavGlyphs.close(),
                                    contentDescription = "Unlink folder",
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Smart Library Preferences (persisted locally)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.panelElevated,
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("usb_library_preferences_card")
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.usb_smart_prefs_title),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    FilterChip(
                        selected = uiState.autoRefreshOnReconnect,
                        onClick = { playUiClick(); onToggleAutoRefresh(!uiState.autoRefreshOnReconnect) },
                        label = {
                            Text(
                                text = stringResource(R.string.usb_smart_auto_refresh),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accentContainer,
                            selectedLabelColor = palette.accent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("usb_pref_auto_refresh_chip")
                    )
                    FilterChip(
                        selected = uiState.rememberLastFolder,
                        onClick = { playUiClick(); onToggleRememberLastFolder(!uiState.rememberLastFolder) },
                        label = {
                            Text(
                                text = stringResource(R.string.usb_smart_remember_folder),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accentContainer,
                            selectedLabelColor = palette.accent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("usb_pref_remember_folder_chip")
                    )
                }
            }

            // Honest Android 10 permission notice
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = palette.backgroundTop.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.info(),
                        contentDescription = null,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Android uses scoped folder access (no broad storage permission required). Grant a USB drive once to browse offline.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun DetectedDeviceCard(
    device: UsbDetectedDevice,
    onGrantAccess: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.panelElevated,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("usb_detected_device_${device.id}")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (device.isRemovableUsb) {
                        AutoDeckKiaVehicleMediaGlyphs.usb()
                    } else {
                        AutoDeckKiaVehicleMediaGlyphs.storage()
                    },
                    contentDescription = null,
                    tint = if (device.isRemovableUsb) palette.accent else palette.iconPrimary,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = device.label,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = device.detailText,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            }

            StorageMeter(storageInfo = device.storageInfo)

            if (device.isMounted && !device.isLinked) {
                Button(
                    onClick = { playUiClick(); onGrantAccess() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("usb_grant_volume_${device.id}")
                ) {
                    Text("Grant Access", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun StorageMeter(storageInfo: UsbStorageInfo) {
    val palette = LocalAutoDeckTheme.current
    if (!storageInfo.isAvailable) {
        Text(
            text = "Storage capacity unavailable via Android",
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary
        )
        return
    }
    val usedFraction = storageInfo.usedFraction ?: 0f
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        LinearProgressIndicator(
            progress = { usedFraction },
            color = if (usedFraction > 0.9f) palette.warningAmber else palette.accent,
            trackColor = palette.sliderInactive,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Used: ${UsbFileCentreClassifier.formatBytes(storageInfo.usedBytes ?: 0L)}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
            Text(
                text = "Free: ${UsbFileCentreClassifier.formatBytes(storageInfo.freeBytes ?: 0L)} / ${UsbFileCentreClassifier.formatBytes(storageInfo.totalBytes ?: 0L)}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
        }
    }
}

@Composable
private fun FileBrowserPane(
    uiState: UsbFileCentreUiState,
    onSelectCategory: (UsbFileCategory) -> Unit,
    onSelectSortOption: (UsbSortOption) -> Unit,
    onOpenRecentMedia: (UsbRecentMediaItem) -> Unit,
    onClearRecentMedia: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onNavigateUp: () -> Unit,
    onNavigateBreadcrumb: (Int) -> Unit,
    onOpenFolder: (UsbFileEntry) -> Unit,
    onOpenFile: (UsbFileEntry) -> Unit,
    onOpenFileInfo: (UsbFileEntry) -> Unit,
    onGrantGenericAccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val visibleItems = uiState.visibleEntries

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier.testTag("usb_browser_pane")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Recently Played strip (persisted across sessions; marks disconnected drives honestly)
            if (uiState.recentMedia.isNotEmpty()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("usb_recent_media_section")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.usb_smart_recently_played),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        TextButton(
                            onClick = { playUiClick(); onClearRecentMedia() },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("usb_recent_clear_button")
                        ) {
                            Text(
                                text = stringResource(R.string.usb_smart_clear_recent),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accent
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        uiState.recentMedia.forEachIndexed { index, item ->
                            val available = uiState.isRecentItemAvailable(item)
                            RecentMediaChipCard(
                                item = item,
                                isAvailable = available,
                                index = index,
                                onClick = { playUiClick(); onOpenRecentMedia(item) }
                            )
                        }
                    }
                }
            }

            // Category filter strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UsbFileCategory.entries.forEach { category ->
                    FilterChip(
                        selected = uiState.selectedCategory == category,
                        onClick = { playUiClick(); onSelectCategory(category) },
                        label = { Text(category.label, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accentContainer,
                            selectedLabelColor = palette.accent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("usb_category_${category.key}")
                    )
                }
            }

            // Sort options strip
            if (uiState.activeRoot != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .testTag("usb_sort_chips_row"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${stringResource(R.string.usb_smart_sort_label)}:",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(end = 2.dp)
                    )
                    UsbSortOption.entries.forEach { option ->
                        FilterChip(
                            selected = uiState.sortOption == option,
                            onClick = { playUiClick(); onSelectSortOption(option) },
                            label = {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accentContainer,
                                selectedLabelColor = palette.accent
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("usb_sort_${option.key}")
                        )
                    }
                }
            }

            // Breadcrumbs + Search row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (uiState.breadcrumbs.size > 1) {
                    OutlinedButton(
                        onClick = { playUiClick(); onNavigateUp() },
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("usb_navigate_up_button")
                    ) {
                        Icon(AutoDeckKiaNavGlyphs.arrowBack(), contentDescription = "Up one folder", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Up", maxLines = 1)
                    }
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (uiState.breadcrumbs.isEmpty()) {
                        Text(
                            text = "No folder selected",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textSecondary
                        )
                    } else {
                        uiState.breadcrumbs.forEachIndexed { index, crumb ->
                            if (index > 0) {
                                Icon(
                                    imageVector = AutoDeckKiaNavGlyphs.chevronRight(),
                                    contentDescription = null,
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            TextButton(
                                onClick = { playUiClick(); onNavigateBreadcrumb(index) },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("usb_breadcrumb_$index")
                            ) {
                                Text(
                                    text = crumb.label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (index == uiState.breadcrumbs.lastIndex) FontWeight.SemiBold else FontWeight.Normal
                                    ),
                                    color = if (index == uiState.breadcrumbs.lastIndex) palette.accent else palette.textSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            if (uiState.activeRoot != null) {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Search files or folders...") },
                    singleLine = true,
                    trailingIcon = {
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(AutoDeckKiaNavGlyphs.close(), contentDescription = "Clear search")
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("usb_search_input")
                )
            }

            // Main content list / loading / honest empty state
            when {
                uiState.isLoading -> Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(color = palette.accent)
                        Text(
                            text = if (uiState.isCategoryScanActive) {
                                "Scanning ${uiState.selectedCategory.label.lowercase()} files..."
                            } else {
                                "Reading folder contents..."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }

                uiState.activeRoot == null -> Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("usb_empty_no_drive_card"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaVehicleMediaGlyphs.usb(),
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = if (uiState.connectionStatus == UsbConnectionStatus.REMOVED) {
                                "USB Drive Disconnected"
                            } else {
                                "Ready for USB Storage"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Connect a USB pen drive and tap Grant Access to browse real music, videos, photos, and documents offline.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                        Button(
                            onClick = { playUiClick(); onGrantGenericAccess() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.onAccent
                            ),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text("Select USB Drive or Folder")
                        }
                    }
                }

                visibleItems.isEmpty() -> Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("usb_empty_folder_card"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaVehicleMediaGlyphs.folder(),
                            contentDescription = null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = if (uiState.searchQuery.isNotBlank()) {
                                "No matching files found"
                            } else if (uiState.selectedCategory != UsbFileCategory.ALL) {
                                "No ${uiState.selectedCategory.label.lowercase()} files found here"
                            } else {
                                "This folder is empty"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }
                }

                else -> {
                    Text(
                        text = "${visibleItems.size} item${if (visibleItems.size == 1) "" else "s"}" +
                            if (uiState.isCategoryScanActive) " • Recursive ${uiState.selectedCategory.label} view" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("usb_entries_list"),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(visibleItems, key = { it.uriString }) { entry ->
                            FileEntryRow(
                                entry = entry,
                                onClick = {
                                    playUiClick()
                                    if (entry.isDirectory) onOpenFolder(entry) else onOpenFile(entry)
                                },
                                onInfoClick = if (!entry.isDirectory) {
                                    { playUiClick(); onOpenFileInfo(entry) }
                                } else null
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentMediaChipCard(
    item: UsbRecentMediaItem,
    isAvailable: Boolean,
    index: Int,
    onClick: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val icon = when (item.category) {
        UsbFileCategory.MUSIC -> AutoDeckKiaVehicleMediaGlyphs.musicNote(filled = true)
        UsbFileCategory.VIDEO -> AutoDeckKiaVehicleMediaGlyphs.video(filled = true)
        UsbFileCategory.PHOTOS -> AutoDeckKiaNavGlyphs.image(filled = true)
        UsbFileCategory.DOCUMENTS -> AutoDeckKiaVehicleMediaGlyphs.document(filled = true)
        else -> AutoDeckKiaVehicleMediaGlyphs.storage()
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = palette.panelElevated,
        border = BorderStroke(
            width = 1.dp,
            color = if (isAvailable) palette.accent.copy(alpha = 0.4f) else palette.warningAmber.copy(alpha = 0.5f)
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("usb_recent_item_$index")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = item.category.label,
                tint = if (isAvailable) palette.accent else palette.warningAmber,
                modifier = Modifier.size(18.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = if (isAvailable) palette.textPrimary else palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = when {
                    !isAvailable -> stringResource(R.string.usb_smart_disconnected_badge)
                    item.metadataSummary.isNotBlank() -> item.metadataSummary
                    item.extension.isNotBlank() -> item.extension.uppercase()
                    else -> item.category.label
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isAvailable) palette.textSecondary else palette.warningAmber,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun FileEntryRow(
    entry: UsbFileEntry,
    onClick: () -> Unit,
    onInfoClick: (() -> Unit)? = null
) {
    val palette = LocalAutoDeckTheme.current
    val icon = when {
        entry.isDirectory -> AutoDeckKiaVehicleMediaGlyphs.folder(filled = true)
        entry.category == UsbFileCategory.MUSIC -> AutoDeckKiaVehicleMediaGlyphs.musicNote(filled = true)
        entry.category == UsbFileCategory.VIDEO -> AutoDeckKiaVehicleMediaGlyphs.video(filled = true)
        entry.category == UsbFileCategory.PHOTOS -> AutoDeckKiaNavGlyphs.image(filled = true)
        entry.category == UsbFileCategory.DOCUMENTS -> AutoDeckKiaVehicleMediaGlyphs.document(filled = true)
        else -> AutoDeckKiaVehicleMediaGlyphs.storage()
    }
    val actionHint = when {
        entry.isDirectory -> "Folder"
        entry.category == UsbFileCategory.MUSIC -> "Music Player"
        entry.category == UsbFileCategory.VIDEO -> "Video Player"
        entry.category == UsbFileCategory.PHOTOS -> "View Photo"
        entry.category == UsbFileCategory.DOCUMENTS -> "Preview / Open"
        else -> "Details"
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = palette.panelElevated,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("usb_entry_${entry.name.lowercase().replace(" ", "_")}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (entry.isDirectory) palette.accentContainer else palette.panelMid,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = actionHint,
                        tint = if (entry.isDirectory || entry.category != UsbFileCategory.OTHER) {
                            palette.accent
                        } else {
                            palette.iconPrimary
                        },
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = buildString {
                    if (entry.isDirectory) {
                        append("Folder")
                    } else {
                        if (entry.extension.isNotBlank()) {
                            append(entry.extension.uppercase())
                            append(" • ")
                        }
                        append(UsbFileCentreClassifier.formatBytes(entry.sizeBytes))
                        if (entry.relativeFolder.isNotBlank()) {
                            append(" • ")
                            append(entry.relativeFolder)
                        }
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = actionHint,
                style = MaterialTheme.typography.labelSmall,
                color = palette.accent,
                maxLines = 1
            )
            if (onInfoClick != null) {
                IconButton(
                    onClick = onInfoClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("usb_entry_info_${entry.name.lowercase().replace(" ", "_")}")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.info(),
                        contentDescription = stringResource(R.string.usb_smart_file_info_cd),
                        tint = palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Icon(
                imageVector = AutoDeckKiaNavGlyphs.chevronRight(),
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun StatusBanner(
    icon: ImageVector,
    message: String,
    tint: androidx.compose.ui.graphics.Color,
    actionLabel: String,
    onAction: () -> Unit,
    testTag: String
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.labelMedium,
                color = palette.textPrimary,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onAction,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(actionLabel, color = tint)
            }
        }
    }
}

@Composable
private fun statusAccentColor(status: UsbConnectionStatus): androidx.compose.ui.graphics.Color {
    val palette = LocalAutoDeckTheme.current
    return when (status) {
        UsbConnectionStatus.CONNECTED_READY -> palette.accent
        UsbConnectionStatus.CONNECTED_AWAITING_ACCESS -> palette.warningAmber
        UsbConnectionStatus.REMOVED -> palette.warningAmber
        UsbConnectionStatus.ERROR -> MaterialTheme.colorScheme.error
        UsbConnectionStatus.NO_DEVICE -> palette.textSecondary
    }
}
