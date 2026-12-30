package com.example.ui.gallery

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.gallery.GalleryActiveSource
import com.example.gallery.PhotoGalleryController
import com.example.gallery.PhotoGalleryFolderCard
import com.example.gallery.PhotoGalleryItem
import com.example.gallery.PhotoGalleryUiState
import com.example.gallery.PhotoSortOrder
import com.example.gallery.PhotoViewMode
import com.example.gallery.SlideshowInterval
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground
import com.example.usb.UsbDetectedDevice
import com.example.usb.UsbLinkedRoot

@Composable
fun PhotoGalleryStudioScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val controller = remember(context) { PhotoGalleryController(context) }
    val state by controller.uiState.collectAsStateWithLifecycle()
    val viewerBitmap by controller.viewerBitmap.collectAsStateWithLifecycle()

    val pickPhotosLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 40)
    ) { uris ->
        controller.onPickedPhotosSelected(uris)
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val uri = res.data?.data
        if (uri != null) {
            controller.onFolderRootSelected(uri)
        }
    }

    DisposableEffect(lifecycleOwner, controller) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> controller.start()
                Lifecycle.Event.ON_PAUSE -> controller.stop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            controller.start()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            controller.destroy()
        }
    }

    PhotoGalleryStudioContent(
        state = state,
        viewerBitmap = viewerBitmap,
        loadThumbnail = { item -> controller.loadThumbnail(item) },
        onBack = onBack,
        onPickPhotos = {
            pickPhotosLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        },
        onAddFolder = {
            folderPickerLauncher.launch(controller.createGenericFolderPickerIntent())
        },
        onConnectVolume = { device ->
            folderPickerLauncher.launch(controller.createVolumeAccessIntent(device.id))
        },
        onRefresh = { controller.refresh("Refreshed storage & USB drives.") },
        onSelectAllLinked = { controller.selectAllLinked() },
        onSelectPickedOnly = { controller.selectPickedPhotosOnly() },
        onSelectRoot = { controller.selectRoot(it) },
        onRequestRemoveRoot = { controller.requestRemoveRoot(it) },
        onCancelRemoveRoot = { controller.cancelRemoveRoot() },
        onConfirmRemoveRoot = { controller.confirmRemoveRoot() },
        onSetSortOrder = { controller.setSortOrder(it) },
        onSetViewMode = { controller.setViewMode(it) },
        onOpenSubfolder = { controller.openSubfolder(it) },
        onNavigateBreadcrumb = { controller.navigateToBreadcrumb(it) },
        onOpenViewerAt = { controller.openViewerAt(it) },
        onCloseViewer = { controller.closeViewer() },
        onStepViewer = { controller.stepViewer(it) },
        onToggleSlideshow = { controller.toggleSlideshow() },
        onSelectInterval = { controller.setSlideshowInterval(it) },
        onToggleLoop = { controller.toggleSlideshowLoop() },
        onOpenExternal = { controller.openWithSystemViewer(context, it) },
        onRemovePickedPhoto = { controller.removePickedPhoto(it) },
        onDismissNotice = { controller.dismissNotice() },
        modifier = modifier
    )
}

@Composable
fun PhotoGalleryStudioContent(
    state: PhotoGalleryUiState,
    viewerBitmap: Bitmap?,
    loadThumbnail: suspend (PhotoGalleryItem) -> Bitmap?,
    onBack: () -> Unit,
    onPickPhotos: () -> Unit,
    onAddFolder: () -> Unit,
    onConnectVolume: (UsbDetectedDevice) -> Unit,
    onRefresh: () -> Unit,
    onSelectAllLinked: () -> Unit,
    onSelectPickedOnly: () -> Unit,
    onSelectRoot: (UsbLinkedRoot) -> Unit,
    onRequestRemoveRoot: (UsbLinkedRoot) -> Unit,
    onCancelRemoveRoot: () -> Unit,
    onConfirmRemoveRoot: () -> Unit,
    onSetSortOrder: (PhotoSortOrder) -> Unit,
    onSetViewMode: (PhotoViewMode) -> Unit,
    onOpenSubfolder: (PhotoGalleryFolderCard) -> Unit,
    onNavigateBreadcrumb: (Int) -> Unit,
    onOpenViewerAt: (Int) -> Unit,
    onCloseViewer: () -> Unit,
    onStepViewer: (Int) -> Unit,
    onToggleSlideshow: () -> Unit,
    onSelectInterval: (SlideshowInterval) -> Unit,
    onToggleLoop: () -> Unit,
    onOpenExternal: (PhotoGalleryItem) -> Unit,
    onRemovePickedPhoto: (String) -> Unit,
    onDismissNotice: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val visiblePhotos = state.visiblePhotos

    BackHandler {
        if (state.viewerIndex != null) {
            onCloseViewer()
        } else {
            onBack()
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .testTag("photo_gallery_studio_screen")
    ) {
        ThemeDecorativeBackground(palette = palette, intensity = 0.72f)
        val gridColumns = when {
            maxWidth >= 1000.dp -> 5
            maxWidth >= 760.dp -> 4
            maxWidth >= 520.dp -> 3
            else -> 2
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = {
                        playUiClick()
                        onBack()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("gallery_back_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                        contentDescription = stringResource(R.string.cd_back),
                        tint = palette.iconPrimary
                    )
                }

                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.image(filled = true),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(22.dp)
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.gallery_studio_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${visiblePhotos.size} photos • Zero broad permissions (Photo Picker & SAF)",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (visiblePhotos.size > 1) {
                        OutlinedButton(
                            onClick = {
                                playUiClick()
                                onToggleSlideshow()
                            },
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("gallery_header_slideshow_button")
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaVehicleMediaGlyphs.play(filled = true),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.gallery_slideshow_short), maxLines = 1)
                        }
                    }

                    Button(
                        onClick = {
                            playUiClick()
                            onPickPhotos()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("gallery_pick_photos_button")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.add(),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.gallery_pick_photos_cta), maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = {
                            playUiClick()
                            onAddFolder()
                        },
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("gallery_add_folder_button")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaVehicleMediaGlyphs.folder(),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.gallery_add_folder_usb_cta), maxLines = 1)
                    }

                    IconButton(
                        onClick = {
                            playUiClick()
                            onRefresh()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("gallery_refresh_button")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.refresh(),
                            contentDescription = stringResource(R.string.gallery_refresh),
                            tint = palette.iconPrimary
                        )
                    }
                }
            }

            OemHorizontalAccentDivider()

            // Storage & USB sources strip
            GalleryStorageSourceStrip(
                state = state,
                onSelectAllLinked = onSelectAllLinked,
                onSelectPickedOnly = onSelectPickedOnly,
                onSelectRoot = onSelectRoot,
                onRequestRemoveRoot = onRequestRemoveRoot,
                onConnectVolume = onConnectVolume
            )

            // View Mode + Sort Controls Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PhotoViewMode.entries.forEach { mode ->
                    val enabled = mode == PhotoViewMode.ALL_PHOTOS || state.linkedRoots.any { it.isAvailable }
                    FilterChip(
                        selected = state.viewMode == mode,
                        enabled = enabled,
                        onClick = {
                            playUiClick()
                            onSetViewMode(mode)
                        },
                        label = { Text(mode.label, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accentContainer,
                            selectedLabelColor = palette.textPrimary
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("gallery_view_mode_${mode.name.lowercase()}")
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = stringResource(R.string.gallery_sort_prefix),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )

                PhotoSortOrder.entries.forEach { order ->
                    FilterChip(
                        selected = state.sortOrder == order,
                        onClick = {
                            playUiClick()
                            onSetSortOrder(order)
                        },
                        label = { Text(order.label, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accentContainer,
                            selectedLabelColor = palette.textPrimary
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("gallery_sort_${order.key}")
                    )
                }
            }

            // Status/Error Banner
            val bannerText = state.errorMessage ?: state.noticeMessage
            if (!bannerText.isNullOrBlank()) {
                val isErr = state.errorMessage != null
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isErr) palette.errorCoral.copy(alpha = 0.14f)
                            else palette.accent.copy(alpha = 0.12f)
                        )
                        .border(
                            BorderStroke(
                                1.dp,
                                if (isErr) palette.errorCoral.copy(alpha = 0.45f)
                                else palette.accent.copy(alpha = 0.35f)
                            ),
                            RoundedCornerShape(10.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .testTag(if (isErr) "gallery_error_banner" else "gallery_notice_banner"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = bannerText,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = palette.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onDismissNotice,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.close(),
                            contentDescription = stringResource(R.string.gallery_dismiss_banner),
                            tint = palette.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Breadcrumbs when browsing folders
            if (state.viewMode == PhotoViewMode.FOLDERS &&
                state.activeSource == GalleryActiveSource.FOLDER_ROOT &&
                state.breadcrumbs.isNotEmpty()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .testTag("gallery_breadcrumbs_row"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    state.breadcrumbs.forEachIndexed { idx, crumb ->
                        TextButton(
                            onClick = {
                                playUiClick()
                                onNavigateBreadcrumb(idx)
                            },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(
                                text = crumb.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (idx == state.breadcrumbs.lastIndex) FontWeight.Bold else FontWeight.Normal
                                ),
                                color = if (idx == state.breadcrumbs.lastIndex) palette.accent else palette.textSecondary
                            )
                        }
                        if (idx < state.breadcrumbs.lastIndex) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.chevronRight(),
                                contentDescription = null,
                                tint = palette.textSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            // Main gallery area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when {
                    state.isLoading -> {
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(color = palette.accent)
                            Text(
                                text = stringResource(R.string.gallery_scanning_folders),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                    state.subfolders.isEmpty() && visiblePhotos.isEmpty() -> {
                        GalleryEmptyStateCard(
                            title = stringResource(R.string.gallery_empty_title),
                            description = stringResource(R.string.gallery_empty_desc),
                            onPickPhotos = onPickPhotos,
                            onAddFolder = onAddFolder,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                    else -> {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(gridColumns),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(top = 4.dp, bottom = 14.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("gallery_thumbnail_grid")
                        ) {
                            if (state.viewMode == PhotoViewMode.FOLDERS && state.subfolders.isNotEmpty()) {
                                items(state.subfolders, key = { "dir_${it.documentId}" }) { folder ->
                                    GalleryFolderTileCard(
                                        folder = folder,
                                        onClick = { onOpenSubfolder(folder) }
                                    )
                                }
                            }
                            itemsIndexed(visiblePhotos, key = { _, item -> "img_${item.uriString}" }) { idx, item ->
                                GalleryThumbnailCard(
                                    item = item,
                                    loadThumbnail = loadThumbnail,
                                    onClick = { onOpenViewerAt(idx) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Full-screen Viewer & Slideshow overlay
        val viewerPhoto = state.activeViewerPhoto
        if (viewerPhoto != null && state.viewerIndex != null) {
            PhotoGalleryViewerOverlay(
                photo = viewerPhoto,
                bitmap = viewerBitmap,
                index = state.viewerIndex,
                totalCount = visiblePhotos.size,
                isSlideshowPlaying = state.isSlideshowPlaying,
                slideshowInterval = state.slideshowInterval,
                slideshowLoop = state.slideshowLoop,
                isMissing = state.viewerIsMissing,
                errorMessage = state.viewerError,
                dimensionsText = state.viewerDimensionsText,
                onClose = onCloseViewer,
                onPrev = { onStepViewer(-1) },
                onNext = { onStepViewer(1) },
                onToggleSlideshow = onToggleSlideshow,
                onSelectInterval = onSelectInterval,
                onToggleLoop = onToggleLoop,
                onOpenExternal = onOpenExternal,
                onRemovePicked = onRemovePickedPhoto
            )
        }
    }

    state.pendingRemoveRoot?.let { root ->
        AlertDialog(
            onDismissRequest = onCancelRemoveRoot,
            containerColor = palette.panelMid,
            titleContentColor = palette.textPrimary,
            title = {
                Text(
                    text = stringResource(R.string.gallery_unlink_dialog_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.gallery_unlink_dialog_body, root.label),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        playUiClick()
                        onConfirmRemoveRoot()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.errorCoral,
                        contentColor = palette.onAccent
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("gallery_confirm_unlink_button")
                ) {
                    Text(stringResource(R.string.gallery_unlink_folder))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        playUiClick()
                        onCancelRemoveRoot()
                    },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(stringResource(R.string.onboarding_date_picker_cancel))
                }
            }
        )
    }
}
