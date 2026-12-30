package com.example.ui.gallery

import android.app.Activity
import android.graphics.Bitmap
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.gallery.PhotoGalleryFormatter
import com.example.gallery.PhotoGalleryItem
import com.example.gallery.SlideshowInterval
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import kotlinx.coroutines.delay

@Composable
fun PhotoGalleryViewerOverlay(
    photo: PhotoGalleryItem,
    bitmap: Bitmap?,
    index: Int,
    totalCount: Int,
    isSlideshowPlaying: Boolean,
    slideshowInterval: SlideshowInterval,
    slideshowLoop: Boolean,
    isMissing: Boolean,
    errorMessage: String?,
    dimensionsText: String?,
    onClose: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToggleSlideshow: () -> Unit,
    onSelectInterval: (SlideshowInterval) -> Unit,
    onToggleLoop: () -> Unit,
    onOpenExternal: (PhotoGalleryItem) -> Unit,
    onRemovePicked: ((String) -> Unit)?,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val context = LocalContext.current

    var showChrome by remember { mutableStateOf(true) }
    var showInfoBar by remember { mutableStateOf(false) }
    var zoom by remember(photo.uriString) { mutableFloatStateOf(1f) }
    var pan by remember(photo.uriString) { mutableStateOf(Offset.Zero) }

    BackHandler {
        onClose()
    }

    // Keep screen awake ONLY while slideshow is actively playing
    DisposableEffect(isSlideshowPlaying) {
        val window = (context as? Activity)?.window
        if (isSlideshowPlaying) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            if (isSlideshowPlaying) {
                window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    // Slideshow auto-advance loop
    LaunchedEffect(isSlideshowPlaying, index, slideshowInterval, totalCount, slideshowLoop) {
        if (isSlideshowPlaying && totalCount > 1) {
            delay(slideshowInterval.seconds * 1000L)
            onNext()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { showChrome = !showChrome },
                    onDoubleTap = {
                        if (zoom > 1.05f) {
                            zoom = 1f
                            pan = Offset.Zero
                        } else {
                            zoom = 2.5f
                        }
                    }
                )
            }
            .pointerInput(photo.uriString) {
                detectTransformGestures { _, panChange, zoomChange, _ ->
                    val nextZoom = (zoom * zoomChange).coerceIn(1f, 4f)
                    zoom = nextZoom
                    pan = if (nextZoom > 1.05f) pan + panChange else Offset.Zero
                }
            }
            .testTag("gallery_fullscreen_viewer")
    ) {
        Crossfade(
            targetState = Triple(photo.uriString, bitmap, isMissing),
            animationSpec = tween(durationMillis = 260),
            label = "gallery_photo_crossfade",
            modifier = Modifier.fillMaxSize()
        ) { (_, currentBmp, missing) ->
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                when {
                    missing || !photo.isAvailable -> {
                        Column(
                            modifier = Modifier
                                .padding(28.dp)
                                .testTag("gallery_viewer_missing_notice"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.warning(),
                                contentDescription = null,
                                tint = palette.warningAmber,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                text = stringResource(R.string.gallery_file_unavailable_title),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = errorMessage ?: stringResource(R.string.gallery_file_unavailable_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.78f),
                                textAlign = TextAlign.Center
                            )
                            if (photo.isPickedPhoto && onRemovePicked != null) {
                                OutlinedButton(
                                    onClick = {
                                        playUiClick()
                                        onRemovePicked(photo.uriString)
                                    },
                                    border = BorderStroke(1.dp, palette.errorCoral.copy(alpha = 0.7f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.errorCoral),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("gallery_viewer_remove_missing_button")
                                ) {
                                    Text(stringResource(R.string.gallery_remove_missing_ref))
                                }
                            }
                        }
                    }
                    currentBmp != null -> {
                        Image(
                            bitmap = currentBmp.asImageBitmap(),
                            contentDescription = photo.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = zoom
                                    scaleY = zoom
                                    translationX = pan.x
                                    translationY = pan.y
                                }
                        )
                    }
                    else -> {
                        Text(
                            text = stringResource(R.string.gallery_loading_photo),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.75f)
                        )
                    }
                }
            }
        }

        // Top overlay chrome
        if (showChrome) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color.Black.copy(alpha = 0.62f))
                    .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = {
                        playUiClick()
                        onClose()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("gallery_viewer_close_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.close(),
                        contentDescription = stringResource(R.string.gallery_close_viewer),
                        tint = Color.White
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = photo.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${index + 1} / $totalCount" +
                            if (photo.relativeFolder.isNotBlank()) " • ${photo.relativeFolder}" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = {
                        playUiClick()
                        showInfoBar = !showInfoBar
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("gallery_viewer_info_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.info(filled = showInfoBar),
                        contentDescription = stringResource(R.string.gallery_photo_info),
                        tint = if (showInfoBar) palette.accent else Color.White
                    )
                }

                IconButton(
                    onClick = {
                        playUiClick()
                        onOpenExternal(photo)
                    },
                    enabled = !isMissing && photo.isAvailable,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("gallery_viewer_external_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.externalOpen(),
                        contentDescription = stringResource(R.string.gallery_open_external),
                        tint = if (!isMissing && photo.isAvailable) Color.White else Color.White.copy(alpha = 0.4f)
                    )
                }
            }
        }

        // Side prev/next chevrons
        if (showChrome && totalCount > 1) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.48f),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 12.dp)
            ) {
                IconButton(
                    onClick = {
                        playUiClick()
                        onPrev()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("gallery_viewer_prev_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.chevronLeft(),
                        contentDescription = stringResource(R.string.gallery_prev_photo),
                        tint = Color.White
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.48f),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 12.dp)
            ) {
                IconButton(
                    onClick = {
                        playUiClick()
                        onNext()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("gallery_viewer_next_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.chevronRight(),
                        contentDescription = stringResource(R.string.gallery_next_photo),
                        tint = Color.White
                    )
                }
            }
        }

        // Bottom slideshow + info controls
        if (showChrome) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(Color.Black.copy(alpha = 0.68f))
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (showInfoBar) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val parts = buildList {
                            dimensionsText?.let { add(it) }
                            if (photo.sizeBytes > 0L) add(PhotoGalleryFormatter.formatSize(photo.sizeBytes))
                            if (photo.lastModifiedMs > 0L) add(PhotoGalleryFormatter.formatDate(photo.lastModifiedMs))
                            if (photo.mimeType.isNotBlank()) add(photo.mimeType)
                        }
                        Text(
                            text = parts.joinToString("  •  ").ifBlank { "No metadata available" },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.testTag("gallery_viewer_info_strip")
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            playUiClick()
                            onToggleSlideshow()
                        },
                        enabled = totalCount > 1,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("gallery_slideshow_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (isSlideshowPlaying) {
                                AutoDeckKiaVehicleMediaGlyphs.pause(filled = true)
                            } else {
                                AutoDeckKiaVehicleMediaGlyphs.play(filled = true)
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(
                                if (isSlideshowPlaying) R.string.gallery_pause_slideshow
                                else R.string.gallery_start_slideshow
                            ),
                            maxLines = 1
                        )
                    }

                    SlideshowInterval.entries.forEach { interval ->
                        FilterChip(
                            selected = slideshowInterval == interval,
                            onClick = {
                                playUiClick()
                                onSelectInterval(interval)
                            },
                            label = { Text(interval.label, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accent,
                                selectedLabelColor = palette.onAccent,
                                labelColor = Color.White
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("gallery_interval_${interval.seconds}s")
                        )
                    }

                    FilterChip(
                        selected = slideshowLoop,
                        onClick = {
                            playUiClick()
                            onToggleLoop()
                        },
                        label = { Text(stringResource(R.string.gallery_loop_label), maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.statusGreen.copy(alpha = 0.28f),
                            selectedLabelColor = Color.White,
                            labelColor = Color.White.copy(alpha = 0.8f)
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("gallery_loop_toggle")
                    )

                    if (zoom > 1.05f) {
                        OutlinedButton(
                            onClick = {
                                zoom = 1f
                                pan = Offset.Zero
                            },
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.5f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(stringResource(R.string.gallery_reset_zoom), maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
