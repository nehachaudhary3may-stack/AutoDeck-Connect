package com.example.ui.usb

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.usb.UsbFileCentreClassifier
import com.example.usb.UsbFileEntry
import com.example.usb.UsbLinkedRoot

@Composable
internal fun UsbPhotoViewerDialog(
    entry: UsbFileEntry,
    bitmap: Bitmap?,
    isLoading: Boolean,
    errorMessage: String?,
    currentIndex: Int,
    totalCount: Int,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onOpenExternal: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = palette.backgroundBottom,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, palette.borderSubtle),
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
                .testTag("usb_photo_viewer_dialog")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = { playUiClick(); onDismiss() },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("usb_photo_viewer_close_button")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.close(),
                            contentDescription = "Close photo viewer",
                            tint = palette.iconPrimary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val counterText = if (totalCount > 1) "${currentIndex + 1} / $totalCount • " else ""
                        val sizeText = if (entry.sizeBytes > 0L) UsbFileCentreClassifier.formatBytes(entry.sizeBytes) else "Unknown size"
                        Text(
                            text = "$counterText$sizeText",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                    OutlinedButton(
                        onClick = { playUiClick(); onOpenExternal() },
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("usb_photo_open_external_button")
                    ) {
                        Text("Open With App", maxLines = 1)
                    }
                }

                // Image Canvas
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(palette.backgroundTop)
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        isLoading -> CircularProgressIndicator(color = palette.accent)
                        errorMessage != null -> Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.warning(),
                                contentDescription = null,
                                tint = palette.warningAmber,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                        }
                        bitmap != null -> Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = entry.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // Footer navigation
                if (totalCount > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { playUiClick(); onPrevious() },
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("usb_photo_prev_button")
                        ) {
                            Text("Previous")
                        }
                        Text(
                            text = if (bitmap != null) "${bitmap.width} × ${bitmap.height} px" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                        Button(
                            onClick = { playUiClick(); onNext() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.onAccent
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("usb_photo_next_button")
                        ) {
                            Text("Next")
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun UsbDocumentPreviewDialog(
    entry: UsbFileEntry,
    textPreview: String?,
    truncated: Boolean,
    isLoading: Boolean,
    errorMessage: String?,
    onOpenExternal: () -> Unit,
    onOpenDocumentCentre: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        modifier = Modifier.testTag("usb_document_preview_dialog"),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.document(),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = entry.name,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val dateLabel = UsbFileCentreClassifier.formatModifiedDate(entry.lastModifiedMs)
                Text(
                    text = buildString {
                        append(entry.mimeType)
                        if (entry.sizeBytes > 0L) {
                            append(" • ")
                            append(UsbFileCentreClassifier.formatBytes(entry.sizeBytes))
                        }
                        if (dateLabel.isNotBlank()) {
                            append(" • ")
                            append(dateLabel)
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )

                when {
                    isLoading -> Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = palette.accent, modifier = Modifier.size(28.dp))
                    }
                    errorMessage != null -> Surface(
                        color = palette.panelElevated,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, palette.warningAmber.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.warningAmber,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    textPreview != null -> {
                        Surface(
                            color = palette.backgroundTop,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = textPreview.ifEmpty { "(Empty text file)" },
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                color = palette.textPrimary,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                        if (truncated) {
                            Text(
                                text = "Showing first 64 KB for fast offline reading. Open in a viewer app to read the full file.",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                    else -> Text(
                        text = "In-app text preview supports plain text, CSV, JSON, XML, and log files. Use Open With App to view PDF or Office documents in an installed reader.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))
                OutlinedButton(
                    onClick = { playUiClick(); onDismiss(); onOpenDocumentCentre() },
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("usb_document_open_centre_button")
                ) {
                    Text("Go to Vehicle Document Centre")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { playUiClick(); onOpenExternal() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("usb_document_open_external_button")
            ) {
                Text("Open With App")
            }
        },
        dismissButton = {
            TextButton(
                onClick = { playUiClick(); onDismiss() },
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("Close")
            }
        }
    )
}

@Composable
internal fun UsbFileDetailsDialog(
    entry: UsbFileEntry,
    metadata: com.example.usb.UsbMediaMetadata? = null,
    isMetadataLoading: Boolean = false,
    onOpenExternal: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        modifier = Modifier.testTag("usb_file_details_dialog"),
        title = {
            Text(entry.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Format: ${entry.extension.uppercase().ifBlank { "Unknown" }}", style = MaterialTheme.typography.bodySmall)
                Text("Type: ${entry.mimeType}", style = MaterialTheme.typography.bodySmall)
                Text("Size: ${UsbFileCentreClassifier.formatBytes(entry.sizeBytes)}", style = MaterialTheme.typography.bodySmall)
                val mod = UsbFileCentreClassifier.formatModifiedDate(entry.lastModifiedMs)
                if (mod.isNotBlank()) {
                    Text("Modified: $mod", style = MaterialTheme.typography.bodySmall)
                }
                if (entry.relativeFolder.isNotBlank()) {
                    Text("Folder: ${entry.relativeFolder}", style = MaterialTheme.typography.bodySmall)
                }
                if (isMetadataLoading) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 6.dp)
                    ) {
                        CircularProgressIndicator(
                            color = palette.accent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Text("Reading embedded metadata…", style = MaterialTheme.typography.labelSmall)
                    }
                } else if (metadata != null && metadata.hasAnyField) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Media Metadata",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.accent
                    )
                    metadata.title?.takeIf { it.isNotBlank() }?.let {
                        Text("Title: $it", style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                    }
                    metadata.artist?.takeIf { it.isNotBlank() }?.let {
                        Text("Artist: $it", style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                    }
                    metadata.album?.takeIf { it.isNotBlank() }?.let {
                        Text("Album: $it", style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                    }
                    metadata.durationMs?.takeIf { it > 0L }?.let {
                        Text("Duration: ${UsbFileCentreClassifier.formatDurationMs(it)}", style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                    }
                    if (metadata.width != null && metadata.height != null && metadata.width > 0 && metadata.height > 0) {
                        Text("Resolution: ${metadata.width} × ${metadata.height}", style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                    }
                    metadata.bitrateKbps?.takeIf { it > 0 }?.let {
                        Text("Bitrate: $it kbps", style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { playUiClick(); onOpenExternal() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("usb_details_open_external_button")
            ) { Text("Open With App") }
        },
        dismissButton = {
            TextButton(
                onClick = { playUiClick(); onDismiss() },
                modifier = Modifier.minimumInteractiveComponentSize()
            ) { Text("Close") }
        }
    )
}

@Composable
internal fun UsbDisconnectConfirmDialog(
    root: UsbLinkedRoot,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        modifier = Modifier.testTag("usb_remove_root_dialog"),
        title = { Text("Remove Folder Link?") },
        text = {
            Text("Unlink \"${root.label}\" from Smart USB Library? No files on your USB drive will be deleted.")
        },
        confirmButton = {
            Button(
                onClick = { playUiClick(); onConfirm() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("usb_remove_root_confirm_button")
            ) {
                Icon(AutoDeckKiaNavGlyphs.delete(), contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Unlink")
            }
        },
        dismissButton = {
            TextButton(
                onClick = { playUiClick(); onDismiss() },
                modifier = Modifier.minimumInteractiveComponentSize()
            ) { Text("Cancel") }
        }
    )
}
