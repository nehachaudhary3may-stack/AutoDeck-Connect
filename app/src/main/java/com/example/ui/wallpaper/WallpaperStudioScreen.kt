package com.example.ui.wallpaper

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.wallpaper.WallpaperCatalog
import com.example.wallpaper.WallpaperGalleryFilter
import com.example.wallpaper.WallpaperPresetItem
import com.example.wallpaper.WallpaperScaleMode
import com.example.wallpaper.WallpaperScopeTarget
import com.example.wallpaper.WallpaperSlot
import com.example.wallpaper.WallpaperSlotConfig
import com.example.wallpaper.WallpaperSourceKind
import com.example.wallpaper.WallpaperStudioConfig
import com.example.wallpaper.WallpaperStudioEngine
import java.io.File

@Composable
fun WallpaperStudioScreen(
    savedConfig: WallpaperStudioConfig,
    isCurrentlyLightTheme: Boolean,
    isImporting: Boolean = false,
    onSaveConfig: (WallpaperStudioConfig) -> Unit,
    onImportImage: (Uri, WallpaperSlot, onImported: (WallpaperSlotConfig) -> Unit) -> Unit,
    onRestoreDefaults: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    var draft by remember(savedConfig) { mutableStateOf(savedConfig) }
    var activeSlot by remember {
        mutableStateOf(if (isCurrentlyLightTheme) WallpaperSlot.DAY else WallpaperSlot.NIGHT)
    }
    var galleryFilter by remember { mutableStateOf(WallpaperGalleryFilter.ALL) }

    val activeSlotConfig = draft.slot(activeSlot)
    val filteredPresets = remember(galleryFilter) {
        WallpaperCatalog.allPresets.filter { galleryFilter.matches(it.kind) }
    }

    // Zero-permission Photo Picker for local device storage
    val devicePhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onImportImage(uri, activeSlot) { importedSlot ->
                draft = draft.withSlot(activeSlot, importedSlot)
            }
        }
    }

    // Zero-permission SAF picker for USB / OTG flash drives & files
    val usbDocumentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportImage(uri, activeSlot) { importedSlot ->
                draft = draft.withSlot(activeSlot, importedSlot)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .testTag("wallpaper_studio_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header Bar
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
                    .testTag("wallpaper_studio_back_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                    contentDescription = stringResource(R.string.cd_back),
                    tint = palette.iconPrimary,
                    modifier = Modifier.size(24.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.wallpaper_studio_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.wallpaper_studio_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    val defaults = WallpaperStudioEngine.restoreDefaults()
                    draft = defaults
                    onRestoreDefaults()
                },
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("wallpaper_studio_restore_default_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.restore(),
                    contentDescription = null,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.wallpaper_studio_restore_default), maxLines = 1)
            }

            Button(
                onClick = {
                    playUiClick()
                    onSaveConfig(draft.sanitized())
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("wallpaper_studio_save_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.check(),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.wallpaper_studio_save), maxLines = 1)
            }
        }

        // Responsive Split Layout (Wide head-unit landscape vs compact portrait)
        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isWide = maxWidth >= 780.dp
            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    WallpaperPreviewAndAdjustPane(
                        draft = draft,
                        activeSlot = activeSlot,
                        activeSlotConfig = activeSlotConfig,
                        onSelectSlot = { activeSlot = it },
                        onUpdateSlot = { next -> draft = draft.withSlot(activeSlot, next) },
                        onCopyToOther = {
                            draft = WallpaperStudioEngine.copySlotToOther(draft, activeSlot)
                        },
                        onRemoveSlot = {
                            draft = WallpaperStudioEngine.removeSlot(draft, activeSlot)
                        },
                        modifier = Modifier
                            .weight(0.95f)
                            .verticalScroll(rememberScrollState())
                    )
                    WallpaperGalleryAndScopePane(
                        draft = draft,
                        activeSlot = activeSlot,
                        activeSlotConfig = activeSlotConfig,
                        filter = galleryFilter,
                        presets = filteredPresets,
                        isImporting = isImporting,
                        onFilterChange = { galleryFilter = it },
                        onSelectPreset = { preset ->
                            draft = WallpaperStudioEngine.selectPreset(draft, activeSlot, preset)
                        },
                        onImportFromDevice = {
                            devicePhotoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onImportFromUsb = {
                            usbDocumentPicker.launch(arrayOf("image/*"))
                        },
                        onToggleScope = { scope ->
                            draft = WallpaperStudioEngine.toggleScope(draft, scope)
                        },
                        modifier = Modifier
                            .weight(1.05f)
                            .verticalScroll(rememberScrollState())
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    WallpaperPreviewAndAdjustPane(
                        draft = draft,
                        activeSlot = activeSlot,
                        activeSlotConfig = activeSlotConfig,
                        onSelectSlot = { activeSlot = it },
                        onUpdateSlot = { next -> draft = draft.withSlot(activeSlot, next) },
                        onCopyToOther = {
                            draft = WallpaperStudioEngine.copySlotToOther(draft, activeSlot)
                        },
                        onRemoveSlot = {
                            draft = WallpaperStudioEngine.removeSlot(draft, activeSlot)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    WallpaperGalleryAndScopePane(
                        draft = draft,
                        activeSlot = activeSlot,
                        activeSlotConfig = activeSlotConfig,
                        filter = galleryFilter,
                        presets = filteredPresets,
                        isImporting = isImporting,
                        onFilterChange = { galleryFilter = it },
                        onSelectPreset = { preset ->
                            draft = WallpaperStudioEngine.selectPreset(draft, activeSlot, preset)
                        },
                        onImportFromDevice = {
                            devicePhotoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onImportFromUsb = {
                            usbDocumentPicker.launch(arrayOf("image/*"))
                        },
                        onToggleScope = { scope ->
                            draft = WallpaperStudioEngine.toggleScope(draft, scope)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun WallpaperPreviewAndAdjustPane(
    draft: WallpaperStudioConfig,
    activeSlot: WallpaperSlot,
    activeSlotConfig: WallpaperSlotConfig,
    onSelectSlot: (WallpaperSlot) -> Unit,
    onUpdateSlot: (WallpaperSlotConfig) -> Unit,
    onCopyToOther: () -> Unit,
    onRemoveSlot: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val otherSlot = if (activeSlot == WallpaperSlot.DAY) WallpaperSlot.NIGHT else WallpaperSlot.DAY

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Day / Night Slot Switcher
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            WallpaperSlot.entries.forEach { slot ->
                val selected = activeSlot == slot
                val icon = if (slot == WallpaperSlot.DAY) {
                    AutoDeckKiaVehicleMediaGlyphs.sun(filled = selected)
                } else {
                    AutoDeckKiaVehicleMediaGlyphs.moon(filled = selected)
                }
                FilterChip(
                    selected = selected,
                    onClick = {
                        playUiClick()
                        onSelectSlot(slot)
                    },
                    leadingIcon = {
                        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    label = { Text("${slot.label} Wallpaper", maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.accent,
                        selectedLabelColor = palette.onAccent,
                        selectedLeadingIconColor = palette.onAccent
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("wallpaper_slot_${slot.key}")
                )
            }
        }

        // Interactive 16:9 Live Preview Stage (drag to reposition)
        val previewScrimAlpha = WallpaperStudioEngine.effectiveReadableScrimPercent(activeSlotConfig) / 100f
        Surface(
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
            color = palette.panelMid,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(16.dp))
                .pointerInput(activeSlotConfig.kind, activeSlotConfig.presetId, activeSlotConfig.customFilePath, activeSlotConfig.zoom) {
                    detectDragGestures { change, dragAmount ->
                        if (activeSlotConfig.kind == WallpaperSourceKind.BUILTIN_PHOTO ||
                            activeSlotConfig.kind == WallpaperSourceKind.CUSTOM_FILE
                        ) {
                            change.consume()
                            val nextX = (activeSlotConfig.panX + dragAmount.x / size.width * 2.5f).coerceIn(-1f, 1f)
                            val nextY = (activeSlotConfig.panY + dragAmount.y / size.height * 2.5f).coerceIn(-1f, 1f)
                            onUpdateSlot(activeSlotConfig.copy(panX = nextX, panY = nextY))
                        }
                    }
                }
                .testTag("wallpaper_live_preview")
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                WallpaperSlotPreviewContent(
                    slot = activeSlotConfig,
                    fallbackBg = palette.backgroundTop,
                    modifier = Modifier.fillMaxSize()
                )
                if (previewScrimAlpha > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(palette.backgroundTop.copy(alpha = previewScrimAlpha))
                    )
                }

                // Sample legible OEM card overlay inside preview to confirm text contrast
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.panelMid.copy(alpha = 0.84f),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(14.dp)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Text(
                            text = "${activeSlot.label} Preview • 16:9",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = if (activeSlotConfig.isConfigured) {
                                "Readable overlay scrim: ${WallpaperStudioEngine.effectiveReadableScrimPercent(activeSlotConfig)}%"
                            } else {
                                "Default AutoDeck theme background"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        }

        if (activeSlotConfig.isPortraitSource) {
            Text(
                text = stringResource(R.string.wallpaper_studio_portrait_hint),
                style = MaterialTheme.typography.labelSmall,
                color = palette.accent
            )
        }

        // Crop, Scale, Position & Readability Scrim Controls
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = palette.panelMid,
            border = BorderStroke(1.dp, palette.borderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WallpaperScaleMode.entries.forEach { mode ->
                        FilterChip(
                            selected = activeSlotConfig.scaleMode == mode,
                            onClick = {
                                playUiClick()
                                onUpdateSlot(activeSlotConfig.copy(scaleMode = mode))
                            },
                            label = { Text(mode.label, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accent,
                                selectedLabelColor = palette.onAccent
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("wallpaper_scale_${mode.key}")
                        )
                    }
                }

                LabeledSlider(
                    label = "Readability Scrim (${WallpaperStudioEngine.effectiveReadableScrimPercent(activeSlotConfig)}%)",
                    value = activeSlotConfig.scrimPercent.toFloat(),
                    valueRange = 0f..85f,
                    testTag = "wallpaper_scrim_slider",
                    onValueChange = { onUpdateSlot(activeSlotConfig.copy(scrimPercent = it.toInt())) }
                )

                if (activeSlotConfig.kind == WallpaperSourceKind.BUILTIN_PHOTO ||
                    activeSlotConfig.kind == WallpaperSourceKind.CUSTOM_FILE
                ) {
                    LabeledSlider(
                        label = "Zoom (${String.format("%.1fx", activeSlotConfig.zoom)})",
                        value = activeSlotConfig.zoom,
                        valueRange = 1f..2.2f,
                        testTag = "wallpaper_zoom_slider",
                        onValueChange = { onUpdateSlot(activeSlotConfig.copy(zoom = it)) }
                    )
                    LabeledSlider(
                        label = "Horizontal Position",
                        value = activeSlotConfig.panX,
                        valueRange = -1f..1f,
                        testTag = "wallpaper_pan_x_slider",
                        onValueChange = { onUpdateSlot(activeSlotConfig.copy(panX = it)) }
                    )
                    LabeledSlider(
                        label = "Vertical Position",
                        value = activeSlotConfig.panY,
                        valueRange = -1f..1f,
                        testTag = "wallpaper_pan_y_slider",
                        onValueChange = { onUpdateSlot(activeSlotConfig.copy(panY = it)) }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        enabled = activeSlotConfig.isConfigured,
                        onClick = {
                            playUiClick()
                            onUpdateSlot(activeSlotConfig.copy(zoom = 1f, panX = 0f, panY = 0f))
                        },
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("wallpaper_reset_crop_button")
                    ) {
                        Text("Center", maxLines = 1)
                    }

                    OutlinedButton(
                        enabled = draft.slot(activeSlot).isConfigured,
                        onClick = {
                            playUiClick()
                            onCopyToOther()
                        },
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("wallpaper_copy_other_button")
                    ) {
                        Text("Copy to ${otherSlot.label}", maxLines = 1)
                    }

                    OutlinedButton(
                        enabled = activeSlotConfig.isConfigured,
                        onClick = {
                            playUiClick()
                            onRemoveSlot()
                        },
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("wallpaper_remove_button")
                    ) {
                        Text(stringResource(R.string.wallpaper_studio_remove), color = palette.accent, maxLines = 1)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WallpaperGalleryAndScopePane(
    draft: WallpaperStudioConfig,
    activeSlot: WallpaperSlot,
    activeSlotConfig: WallpaperSlotConfig,
    filter: WallpaperGalleryFilter,
    presets: List<WallpaperPresetItem>,
    isImporting: Boolean,
    onFilterChange: (WallpaperGalleryFilter) -> Unit,
    onSelectPreset: (WallpaperPresetItem) -> Unit,
    onImportFromDevice: () -> Unit,
    onImportFromUsb: () -> Unit,
    onToggleScope: (WallpaperScopeTarget) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Import Actions (Zero-permission Photo Picker & USB SAF)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = palette.panelMid,
            border = BorderStroke(1.dp, palette.borderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Import ${activeSlot.label} Wallpaper",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        enabled = !isImporting,
                        onClick = {
                            playUiClick()
                            onImportFromDevice()
                        },
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("wallpaper_import_device_button")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.image(filled = true),
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (isImporting) "Importing…" else "Device Photos", maxLines = 1)
                    }

                    OutlinedButton(
                        enabled = !isImporting,
                        onClick = {
                            playUiClick()
                            onImportFromUsb()
                        },
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("wallpaper_import_usb_button")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaVehicleMediaGlyphs.usb(),
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("USB / Files", maxLines = 1)
                    }
                }
            }
        }

        // Gallery Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WallpaperGalleryFilter.entries.forEach { item ->
                FilterChip(
                    selected = filter == item,
                    onClick = {
                        playUiClick()
                        onFilterChange(item)
                    },
                    label = { Text(item.label, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.accent,
                        selectedLabelColor = palette.onAccent
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("wallpaper_filter_${item.key}")
                )
            }
        }

        // Built-in Wallpaper Gallery (2-column grid of crisp 16:9 tiles)
        presets.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { preset ->
                    val isSelected = activeSlotConfig.kind == preset.kind && activeSlotConfig.presetId == preset.id
                    WallpaperPresetCard(
                        preset = preset,
                        isSelected = isSelected,
                        onClick = {
                            playUiClick()
                            onSelectPreset(preset)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.6f))

        // Apply to Supported AutoDeck Screens
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = palette.panelMid,
            border = BorderStroke(1.dp, palette.borderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.wallpaper_studio_scopes_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    WallpaperScopeTarget.entries.forEach { scope ->
                        val enabled = scope in draft.enabledScopes
                        FilterChip(
                            selected = enabled,
                            onClick = {
                                playUiClick()
                                onToggleScope(scope)
                            },
                            label = { Text(scope.label, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accent,
                                selectedLabelColor = palette.onAccent
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("wallpaper_scope_${scope.key}")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WallpaperPresetCard(
    preset: WallpaperPresetItem,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val shape = RoundedCornerShape(14.dp)

    Surface(
        shape = shape,
        color = palette.panelElevated,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) palette.accent else palette.borderSubtle
        ),
        modifier = modifier
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag("wallpaper_preset_${preset.id}")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
            ) {
                when (preset.kind) {
                    WallpaperSourceKind.BUILTIN_PHOTO -> {
                        val resId = preset.drawableResId
                        if (resId != null) {
                            val previewPainter = if (LocalInspectionMode.current) painterResource(resId) else null
                            AsyncImage(
                                model = resId,
                                contentDescription = preset.title,
                                placeholder = previewPainter,
                                error = previewPainter,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    WallpaperSourceKind.GRADIENT -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Brush.linearGradient(listOf(preset.startColor, preset.endColor)))
                        )
                    }
                    WallpaperSourceKind.SOLID -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(preset.startColor)
                        )
                    }
                    else -> Unit
                }

                if (isSelected) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = palette.accent,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.check(),
                            contentDescription = "Selected",
                            tint = palette.onAccent,
                            modifier = Modifier
                                .padding(4.dp)
                                .size(14.dp)
                        )
                    }
                }
            }

            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                Text(
                    text = preset.title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (preset.recommendedForDay) "Best for Day" else "Best for Night",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun WallpaperSlotPreviewContent(
    slot: WallpaperSlotConfig,
    fallbackBg: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    val contentScale = if (slot.scaleMode == WallpaperScaleMode.FIT) ContentScale.Fit else ContentScale.Crop
    val transformMod = modifier.graphicsLayer {
        scaleX = slot.zoom
        scaleY = slot.zoom
        translationX = size.width * 0.35f * slot.panX * (slot.zoom - 1f).coerceAtLeast(0.18f)
        translationY = size.height * 0.35f * slot.panY * (slot.zoom - 1f).coerceAtLeast(0.18f)
    }

    when (slot.kind) {
        WallpaperSourceKind.BUILTIN_PHOTO -> {
            val resId = WallpaperCatalog.findById(slot.presetId)?.drawableResId
            if (resId != null) {
                val previewPainter = if (LocalInspectionMode.current) painterResource(resId) else null
                AsyncImage(
                    model = resId,
                    contentDescription = "Wallpaper preview",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = contentScale,
                    modifier = transformMod
                )
            } else {
                Box(modifier = modifier.background(fallbackBg))
            }
        }
        WallpaperSourceKind.GRADIENT -> {
            val preset = WallpaperCatalog.findById(slot.presetId)
            if (preset != null) {
                Box(modifier = modifier.background(Brush.linearGradient(listOf(preset.startColor, preset.endColor))))
            } else {
                Box(modifier = modifier.background(fallbackBg))
            }
        }
        WallpaperSourceKind.SOLID -> {
            val preset = WallpaperCatalog.findById(slot.presetId)
            Box(modifier = modifier.background(preset?.startColor ?: fallbackBg))
        }
        WallpaperSourceKind.CUSTOM_FILE -> {
            val bmp: ImageBitmap? = remember(slot.customFilePath) {
                if (slot.customFilePath.isBlank()) null
                else runCatching {
                    val file = File(slot.customFilePath)
                    if (file.exists() && file.canRead() && file.length() > 0L) {
                        BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
                    } else null
                }.getOrNull()
            }
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = "Custom wallpaper preview",
                    contentScale = contentScale,
                    modifier = transformMod
                )
            } else {
                Box(modifier = modifier.background(fallbackBg))
            }
        }
        WallpaperSourceKind.NONE -> {
            Box(modifier = modifier.background(fallbackBg))
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    testTag: String,
    onValueChange: (Float) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = palette.textSecondary
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = palette.accent,
                activeTrackColor = palette.accent
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .testTag(testTag)
        )
    }
}
