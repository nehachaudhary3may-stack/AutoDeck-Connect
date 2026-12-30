package com.example.ui.vehiclecare

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DocumentFileAvailability
import com.example.data.DocumentFileInspection
import com.example.data.TrackedVehicleDocument
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemPanelCard
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

internal fun formatGloveboxSize(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val kb = bytes / 1024.0
    return if (kb >= 1024.0) {
        String.format(Locale.US, "%.1f MB", kb / 1024.0)
    } else {
        "${kb.toLong().coerceAtLeast(1L)} KB"
    }
}

@Composable
internal fun GloveboxOverviewStrip(
    attachedAvailableCount: Int,
    missingFileCount: Int,
    linkedReceiptsCount: Int,
    totalBytes: Long,
    onOpenMaintenanceClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val accentBorder = if (missingFileCount > 0) {
        palette.errorCoral.copy(alpha = 0.55f)
    } else {
        palette.borderSubtle
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.panelElevated.copy(alpha = 0.48f))
            .border(BorderStroke(1.dp, accentBorder), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("glovebox_overview_strip"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = AutoDeckKiaVehicleMediaGlyphs.document(),
            contentDescription = null,
            tint = if (missingFileCount > 0) palette.errorCoral else palette.accent,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = buildString {
                append(attachedAvailableCount)
                append(if (attachedAvailableCount == 1) " file stored" else " files stored")
                if (totalBytes > 0L) {
                    append(" • ")
                    append(formatGloveboxSize(totalBytes))
                }
                if (linkedReceiptsCount > 0) {
                    append(" • ")
                    append(linkedReceiptsCount)
                    append(if (linkedReceiptsCount == 1) " service receipt" else " service receipts")
                }
            },
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum"
            ),
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        if (missingFileCount > 0) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.errorCoral.copy(alpha = 0.16f))
                    .border(BorderStroke(1.dp, palette.errorCoral.copy(alpha = 0.5f)), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
                    .testTag("glovebox_missing_count_badge")
            ) {
                Text(
                    text = stringResource(R.string.glovebox_missing_files_badge, missingFileCount),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.errorCoral,
                    maxLines = 1
                )
            }
        }

        TextButton(
            onClick = {
                playUiClick()
                onOpenMaintenanceClick()
            },
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("glovebox_open_service_history_button")
        ) {
            Text(
                text = stringResource(R.string.glovebox_service_history_link),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = palette.accent,
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun GloveboxFileStatusBadge(
    inspection: DocumentFileInspection,
    hasAttachmentMetadata: Boolean,
    testTag: String
) {
    val palette = LocalAutoDeckTheme.current
    val (label, tint) = when {
        !hasAttachmentMetadata -> stringResource(R.string.glovebox_file_none) to palette.textSecondary
        inspection.isAvailable -> {
            val typeLabel = when {
                inspection.isPdf -> "PDF"
                inspection.isImage -> "Photo"
                else -> "File"
            }
            "$typeLabel • ${formatGloveboxSize(inspection.sizeBytes)}" to palette.statusGreen
        }
        inspection.availability == DocumentFileAvailability.MISSING_OR_MOVED ->
            stringResource(R.string.glovebox_file_missing) to palette.errorCoral
        inspection.availability == DocumentFileAvailability.UNREADABLE ->
            stringResource(R.string.glovebox_file_unreadable) to palette.errorCoral
        inspection.availability == DocumentFileAvailability.INVALID_PATH ->
            stringResource(R.string.glovebox_file_unavailable) to palette.warningAmber
        else -> stringResource(R.string.glovebox_file_none) to palette.textSecondary
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(tint.copy(alpha = 0.14f))
            .border(BorderStroke(1.dp, tint.copy(alpha = 0.45f)), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = tint,
            maxLines = 1
        )
    }
}

private sealed interface PdfRenderResult {
    data object Loading : PdfRenderResult
    data class Ready(val bitmap: Bitmap, val pageCount: Int, val pageIndex: Int) : PdfRenderResult
    data class Error(val message: String) : PdfRenderResult
}

@Composable
internal fun PdfInlinePreviewBox(
    localPath: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    var currentPage by remember(localPath) { mutableIntStateOf(0) }

    val renderState by produceState<PdfRenderResult>(
        initialValue = PdfRenderResult.Loading,
        key1 = localPath,
        key2 = currentPage
    ) {
        value = withContext(Dispatchers.IO) {
            renderPdfPage(localPath, currentPage)
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        when (val state = renderState) {
            PdfRenderResult.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.panelElevated.copy(alpha = 0.55f))
                        .border(BorderStroke(1.dp, palette.borderSubtle), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = palette.accent,
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 2.5.dp
                    )
                }
            }
            is PdfRenderResult.Ready -> {
                Image(
                    bitmap = state.bitmap.asImageBitmap(),
                    contentDescription = "PDF page ${state.pageIndex + 1} of ${state.pageCount}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.panelElevated)
                        .border(BorderStroke(1.dp, palette.borderSubtle), RoundedCornerShape(12.dp))
                        .testTag("doc_attachment_pdf_preview")
                )
                if (state.pageCount > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                playUiClick()
                                currentPage = (currentPage - 1).coerceAtLeast(0)
                            },
                            enabled = state.pageIndex > 0,
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("doc_attachment_pdf_prev")
                        ) {
                            Text(text = stringResource(R.string.glovebox_pdf_prev))
                        }
                        Text(
                            text = stringResource(
                                R.string.glovebox_pdf_page_indicator,
                                state.pageIndex + 1,
                                state.pageCount
                            ),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.textSecondary
                        )
                        OutlinedButton(
                            onClick = {
                                playUiClick()
                                currentPage = (currentPage + 1).coerceAtMost(state.pageCount - 1)
                            },
                            enabled = state.pageIndex < state.pageCount - 1,
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("doc_attachment_pdf_next")
                        ) {
                            Text(text = stringResource(R.string.glovebox_pdf_next))
                        }
                    }
                }
            }
            is PdfRenderResult.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.warningAmber.copy(alpha = 0.12f))
                        .border(BorderStroke(1.dp, palette.warningAmber.copy(alpha = 0.45f)), RoundedCornerShape(12.dp))
                        .padding(14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary
                    )
                }
            }
        }
    }
}

private fun renderPdfPage(localPath: String, requestedPage: Int): PdfRenderResult {
    return runCatching {
        val file = File(localPath)
        if (!file.exists() || !file.isFile || file.length() <= 0L) {
            return PdfRenderResult.Error("PDF file is unavailable or empty.")
        }
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                if (renderer.pageCount <= 0) {
                    return PdfRenderResult.Error("This PDF contains no readable pages.")
                }
                val safeIndex = requestedPage.coerceIn(0, renderer.pageCount - 1)
                renderer.openPage(safeIndex).use { page ->
                    val maxDim = 1080
                    val scale = minOf(
                        maxDim.toFloat() / page.width.coerceAtLeast(1),
                        maxDim.toFloat() / page.height.coerceAtLeast(1)
                    ).coerceIn(0.5f, 2.0f)
                    val bmpWidth = (page.width * scale).toInt().coerceAtLeast(1)
                    val bmpHeight = (page.height * scale).toInt().coerceAtLeast(1)
                    val bitmap = Bitmap.createBitmap(bmpWidth, bmpHeight, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(AndroidColor.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    PdfRenderResult.Ready(
                        bitmap = bitmap,
                        pageCount = renderer.pageCount,
                        pageIndex = safeIndex
                    )
                }
            }
        }
    }.getOrElse {
        PdfRenderResult.Error("Unable to render PDF preview here. Try opening it in a system viewer.")
    }
}

@Composable
internal fun ConfirmRemoveAttachmentDialog(
    document: TrackedVehicleDocument,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val message = if (document.isServiceReceiptLink) {
        stringResource(R.string.glovebox_remove_receipt_confirm_desc, document.title)
    } else {
        stringResource(R.string.glovebox_remove_file_confirm_desc, document.attachmentName, document.title)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        titleContentColor = palette.textPrimary,
        title = {
            Text(
                text = stringResource(R.string.glovebox_remove_file_confirm_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    playUiClick()
                    onConfirm()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.errorCoral,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("glovebox_confirm_remove_file_button")
            ) {
                Text(text = stringResource(R.string.glovebox_remove_file_cta))
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    playUiClick()
                    onDismiss()
                },
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(text = stringResource(R.string.onboarding_date_picker_cancel))
            }
        }
    )
}

@Composable
internal fun ConfirmDeleteDocumentDialog(
    document: TrackedVehicleDocument,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        titleContentColor = palette.textPrimary,
        title = {
            Text(
                text = stringResource(R.string.glovebox_delete_doc_confirm_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Text(
                text = stringResource(R.string.glovebox_delete_doc_confirm_desc, document.title),
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    playUiClick()
                    onConfirm()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.errorCoral,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("glovebox_confirm_delete_doc_button")
            ) {
                Text(text = stringResource(R.string.glovebox_delete_doc_cta))
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    playUiClick()
                    onDismiss()
                },
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(text = stringResource(R.string.onboarding_date_picker_cancel))
            }
        }
    )
}

@Composable
internal fun GloveboxEmptyCategoryCard(
    title: String,
    description: String,
    actionLabel: String,
    onActionClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    OemPanelCard(
        cornerRadius = 18.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = AutoDeckKiaVehicleMediaGlyphs.document(),
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(34.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Button(
                onClick = {
                    playUiClick()
                    onActionClick()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("${testTag}_cta")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.add(),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = actionLabel)
            }
        }
    }
}
