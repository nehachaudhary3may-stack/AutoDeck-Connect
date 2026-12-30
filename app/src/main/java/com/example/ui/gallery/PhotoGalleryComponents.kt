package com.example.ui.gallery

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.gallery.GalleryActiveSource
import com.example.gallery.PhotoGalleryFolderCard
import com.example.gallery.PhotoGalleryFormatter
import com.example.gallery.PhotoGalleryItem
import com.example.gallery.PhotoGalleryUiState
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemPanelCard
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.usb.UsbDetectedDevice
import com.example.usb.UsbLinkedRoot

@Composable
fun GalleryStorageSourceStrip(
    state: PhotoGalleryUiState,
    onSelectAllLinked: () -> Unit,
    onSelectPickedOnly: () -> Unit,
    onSelectRoot: (UsbLinkedRoot) -> Unit,
    onRequestRemoveRoot: (UsbLinkedRoot) -> Unit,
    onConnectVolume: (UsbDetectedDevice) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = state.activeSource == GalleryActiveSource.ALL_LINKED,
                onClick = {
                    playUiClick()
                    onSelectAllLinked()
                },
                label = { Text(stringResource(R.string.gallery_source_all), maxLines = 1) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = palette.accent,
                    selectedLabelColor = palette.onAccent
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("gallery_source_all_chip")
            )

            FilterChip(
                selected = state.activeSource == GalleryActiveSource.PICKED_PHOTOS,
                onClick = {
                    playUiClick()
                    onSelectPickedOnly()
                },
                label = {
                    Text(
                        text = stringResource(R.string.gallery_source_picked_count, state.pickedPhotos.size),
                        maxLines = 1
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = palette.accent,
                    selectedLabelColor = palette.onAccent
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("gallery_source_picked_chip")
            )

            state.linkedRoots.forEach { root ->
                val isSelected = state.activeSource == GalleryActiveSource.FOLDER_ROOT &&
                    state.activeRoot?.treeUri == root.treeUri
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) palette.accentContainer else palette.panelMid,
                    border = BorderStroke(
                        1.dp,
                        when {
                            !root.isAvailable -> palette.errorCoral.copy(alpha = 0.65f)
                            isSelected -> palette.accent
                            else -> palette.borderSubtle
                        }
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable {
                            playUiClick()
                            onSelectRoot(root)
                        }
                        .testTag("gallery_linked_root_${root.label}")
                ) {
                    Row(
                        modifier = Modifier.padding(start = 10.dp, end = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (root.isRemovableUsb) {
                                AutoDeckKiaVehicleMediaGlyphs.usb()
                            } else {
                                AutoDeckKiaVehicleMediaGlyphs.folder(filled = true)
                            },
                            contentDescription = null,
                            tint = if (root.isAvailable) palette.accent else palette.errorCoral,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (root.isAvailable) root.label else "${root.label} (Offline)",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (root.isAvailable) palette.textPrimary else palette.errorCoral,
                            maxLines = 1
                        )
                        IconButton(
                            onClick = {
                                playUiClick()
                                onRequestRemoveRoot(root)
                            },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.close(),
                                contentDescription = stringResource(R.string.gallery_unlink_folder),
                                tint = palette.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Show detected unlinked USB drives so user can grant SAF folder access in 1 tap
            state.detectedDevices
                .filter { it.isMounted && !it.isLinked }
                .forEach { dev ->
                    OutlinedButton(
                        onClick = {
                            playUiClick()
                            onConnectVolume(dev)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (dev.isRemovableUsb) palette.statusGreen.copy(alpha = 0.7f) else palette.borderSubtle
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("gallery_connect_device_${dev.id}")
                    ) {
                        Icon(
                            imageVector = if (dev.isRemovableUsb) {
                                AutoDeckKiaVehicleMediaGlyphs.usb()
                            } else {
                                AutoDeckKiaVehicleMediaGlyphs.folder()
                            },
                            contentDescription = null,
                            tint = if (dev.isRemovableUsb) palette.statusGreen else palette.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.gallery_grant_volume_cta, dev.label),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1
                        )
                    }
                }
        }
    }
}

@Composable
fun GalleryThumbnailCard(
    item: PhotoGalleryItem,
    loadThumbnail: suspend (PhotoGalleryItem) -> Bitmap?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    val bitmap by produceState<Bitmap?>(initialValue = null, item.uriString, item.isAvailable) {
        value = if (item.isAvailable) loadThumbnail(item) else null
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.panelMid,
        border = BorderStroke(
            1.dp,
            if (item.isAvailable) palette.borderSubtle else palette.errorCoral.copy(alpha = 0.65f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .clickable {
                playUiClick()
                onClick()
            }
            .testTag("gallery_thumb_card_${item.name}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.25f)
                    .background(palette.backgroundBottom.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center
            ) {
                when {
                    !item.isAvailable -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(8.dp)
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.warning(),
                                contentDescription = stringResource(R.string.gallery_file_unavailable_title),
                                tint = palette.errorCoral,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = stringResource(R.string.gallery_missing_short),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.errorCoral,
                                maxLines = 1
                            )
                        }
                    }
                    bitmap != null -> {
                        Image(
                            bitmap = bitmap!!.asImageBitmap(),
                            contentDescription = item.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    else -> {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.image(),
                            contentDescription = item.name,
                            tint = palette.textSecondary.copy(alpha = 0.6f),
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listOfNotNull(
                        item.relativeFolder.takeIf { it.isNotBlank() },
                        if (item.sizeBytes > 0L) PhotoGalleryFormatter.formatSize(item.sizeBytes) else null
                    ).joinToString(" • ").ifBlank { "Image" },
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun GalleryFolderTileCard(
    folder: PhotoGalleryFolderCard,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.panelElevated.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.35f)),
        modifier = modifier
            .fillMaxWidth()
            .clickable {
                playUiClick()
                onClick()
            }
            .testTag("gallery_folder_card_${folder.name}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = AutoDeckKiaVehicleMediaGlyphs.folder(filled = true),
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(28.dp)
            )
            Text(
                text = folder.name,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = AutoDeckKiaNavGlyphs.chevronRight(),
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun GalleryEmptyStateCard(
    title: String,
    description: String,
    onPickPhotos: () -> Unit,
    onAddFolder: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    OemPanelCard(
        cornerRadius = 18.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("gallery_empty_state_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = AutoDeckKiaNavGlyphs.image(filled = true),
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(44.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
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
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("gallery_empty_pick_photos_button")
                ) {
                    Text(stringResource(R.string.gallery_pick_photos_cta), maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onAddFolder()
                    },
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("gallery_empty_add_folder_button")
                ) {
                    Text(stringResource(R.string.gallery_add_folder_usb_cta), maxLines = 1)
                }
            }
        }
    }
}
