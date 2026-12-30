package com.example.ui.ambient

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.system.LocalUiSoundFeedback
import com.example.system.SystemStatusState
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.components.OemPanelCard
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground
import com.example.ui.widgets.ClockGalleryConfig
import com.example.widgets.WidgetWeatherSnapshot
import java.io.File
import java.time.LocalTime
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScreensaverStudioScreen(
    savedConfig: ScreensaverStudioConfig,
    systemStatus: SystemStatusState,
    vehicleLabel: String,
    clockGalleryConfig: ClockGalleryConfig?,
    weatherSnapshot: WidgetWeatherSnapshot,
    onSaveConfig: (ScreensaverStudioConfig) -> Unit,
    onImportPhoto: (Uri, (String) -> Unit) -> Unit,
    onClearPhoto: () -> Unit,
    onOpenAndroidDisplaySettings: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenClockCollection: (() -> Unit)? = null
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    var draft by remember(savedConfig) { mutableStateOf(savedConfig.sanitized()) }
    var showFullPreview by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }

    val hasUnsavedChanges = draft != savedConfig.sanitized()
    val hasCustomPhotoFile = remember(draft.customPhotoPath) {
        draft.customPhotoPath.isNotBlank() && File(draft.customPhotoPath).exists()
    }

    // Zero-permission Android Photo Picker (Play-policy compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onImportPhoto(uri) { importedPath ->
                draft = draft.copy(
                    customPhotoPath = importedPath,
                    backgroundStyle = ScreensaverBackgroundStyle.CUSTOM_PHOTO,
                    visualMode = ScreensaverVisualMode.PHOTO_SHOWCASE
                )
            }
        }
    }

    BackHandler(enabled = !showFullPreview, onBack = onBack)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .testTag("screensaver_studio_screen")
    ) {
        ThemeDecorativeBackground(palette = palette, intensity = 0.5f)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                .navigationBarsPadding()
        ) {
            // Header bar with Back, Title, Unsaved badge, Preview & Save
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(
                    onClick = {
                        playUiClick()
                        onBack()
                    },
                    modifier = Modifier.testTag("screensaver_studio_back_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                        contentDescription = "Back",
                        tint = palette.textPrimary
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.screensaver_studio_title),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (hasUnsavedChanges) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = palette.accent.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                                modifier = Modifier.testTag("screensaver_studio_unsaved_badge")
                            ) {
                                Text(
                                    text = "Unsaved",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.accent,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "${draft.visualMode.displayName} • ${draft.appearanceMode.displayName} • Timeout: ${draft.inactivityTimeout.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = {
                        playUiClick()
                        showFullPreview = true
                    },
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.accent),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("screensaver_studio_preview_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.play(),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "Preview", maxLines = 1)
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
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier.testTag("screensaver_studio_save_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.check(),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "Save", maxLines = 1)
                }
            }

            OemHorizontalAccentDivider(modifier = Modifier.padding(horizontal = 16.dp))

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                val isWide = maxWidth >= 820.dp
                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Left live preview column
                        Column(
                            modifier = Modifier
                                .weight(0.46f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ScreensaverLivePreviewCard(
                                draft = draft,
                                systemStatus = systemStatus,
                                vehicleLabel = vehicleLabel,
                                onExpandPreview = { showFullPreview = true }
                            )
                            StudioStatusSummaryCard(
                                draft = draft,
                                hasCustomPhotoFile = hasCustomPhotoFile,
                                onOpenAndroidDisplaySettings = onOpenAndroidDisplaySettings,
                                onResetClick = { showResetDialog = true }
                            )
                        }

                        // Right scrollable controls
                        Column(
                            modifier = Modifier
                                .weight(0.54f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ScreensaverControlsContent(
                                draft = draft,
                                hasCustomPhotoFile = hasCustomPhotoFile,
                                onUpdateDraft = { draft = it },
                                onChoosePhoto = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onRemovePhoto = {
                                    onClearPhoto()
                                    draft = draft.copy(
                                        customPhotoPath = "",
                                        backgroundStyle = if (draft.backgroundStyle == ScreensaverBackgroundStyle.CUSTOM_PHOTO) {
                                            ScreensaverBackgroundStyle.THEME_DEFAULT
                                        } else draft.backgroundStyle
                                    )
                                },
                                onOpenClockCollection = onOpenClockCollection
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ScreensaverLivePreviewCard(
                            draft = draft,
                            systemStatus = systemStatus,
                            vehicleLabel = vehicleLabel,
                            onExpandPreview = { showFullPreview = true }
                        )
                        ScreensaverControlsContent(
                            draft = draft,
                            hasCustomPhotoFile = hasCustomPhotoFile,
                            onUpdateDraft = { draft = it },
                            onChoosePhoto = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onRemovePhoto = {
                                onClearPhoto()
                                draft = draft.copy(
                                    customPhotoPath = "",
                                    backgroundStyle = if (draft.backgroundStyle == ScreensaverBackgroundStyle.CUSTOM_PHOTO) {
                                        ScreensaverBackgroundStyle.THEME_DEFAULT
                                    } else draft.backgroundStyle
                                )
                            },
                            onOpenClockCollection = onOpenClockCollection
                        )
                        StudioStatusSummaryCard(
                            draft = draft,
                            hasCustomPhotoFile = hasCustomPhotoFile,
                            onOpenAndroidDisplaySettings = onOpenAndroidDisplaySettings,
                            onResetClick = { showResetDialog = true }
                        )
                    }
                }
            }
        }

        // Fullscreen interactive preview overlay (quick exit right back to Studio)
        AnimatedVisibility(
            visible = showFullPreview,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            AmbientModeOverlay(
                systemStatus = systemStatus,
                onBackToHome = { showFullPreview = false },
                clockStyle = draft.digitalClockStyle,
                themeMode = draft.appearanceMode.toLegacyThemeMode(),
                tapToExitEnabled = draft.tapToExitEnabled,
                showSeconds = draft.showSeconds,
                vehicleLabel = vehicleLabel,
                onSelectClockStyle = { draft = draft.copy(digitalClockStyle = it) },
                onToggleThemeMode = {
                    val next = when (draft.resolveEffectiveMode(palette)) {
                        ResolvedScreensaverTheme.DARK -> ScreensaverAppearanceMode.DAY
                        ResolvedScreensaverTheme.BEIGE -> ScreensaverAppearanceMode.NIGHT
                    }
                    draft = draft.copy(appearanceMode = next)
                },
                clockGalleryConfig = clockGalleryConfig,
                weatherSnapshot = weatherSnapshot,
                studioConfig = draft,
                onSelectClockDesign = { next ->
                    draft = draft.copy(defaultClockDesign = next, clockCollectionEnabled = true)
                }
            )
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = palette.panelMid,
            title = { Text("Restore Defaults?", color = palette.textPrimary) },
            text = {
                Text(
                    "Reset screensaver style, background, day/night appearance, and inactivity timer back to AutoDeck defaults.",
                    color = palette.textSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        playUiClick()
                        draft = ScreensaverStudioConfig()
                        showResetDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    modifier = Modifier.testTag("screensaver_studio_reset_confirm")
                ) { Text("Restore") }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancel", color = palette.textSecondary)
                }
            },
            modifier = Modifier.testTag("screensaver_studio_reset_dialog")
        )
    }
}

@Composable
private fun ScreensaverLivePreviewCard(
    draft: ScreensaverStudioConfig,
    systemStatus: SystemStatusState,
    vehicleLabel: String,
    onExpandPreview: () -> Unit
) {
    val appPalette = LocalAutoDeckTheme.current
    val ssPalette = remember(draft.appearanceMode, appPalette) {
        draft.resolveThemePalette(appPalette)
    }
    val playUiClick = LocalUiSoundFeedback.current

    OemPanelCard(
        cornerRadius = 18.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("screensaver_studio_live_preview")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Live Preview",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = appPalette.textPrimary
                )
                Text(
                    text = "${if (ssPalette.mode == ResolvedScreensaverTheme.BEIGE) "Day" else "Night"} • ${draft.backgroundStyle.displayName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = appPalette.textSecondary
                )
            }

            Surface(
                onClick = {
                    playUiClick()
                    onExpandPreview()
                },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.2.dp, appPalette.borderSubtle),
                color = ssPalette.bgTop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(14.dp))
                    .testTag("screensaver_preview_surface")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clearAndSetSemantics {
                            contentDescription = "${draft.visualMode.displayName} live preview. Tap to expand fullscreen."
                        }
                ) {
                    ScreensaverBackdropLayer(
                        studioConfig = draft,
                        ssPalette = ssPalette,
                        appPalette = appPalette
                    )

                    val previewSec = remember(systemStatus.formattedTime) { LocalTime.now().second }
                    if (draft.clockCollectionEnabled && !draft.useClockGalleryFace) {
                        val previewAppearance = remember(draft, appPalette) {
                            draft.resolveClockAppearance(appPalette)
                        }
                        AutoDeckClockFace(
                            design = draft.defaultClockDesign,
                            appearancePalette = previewAppearance.toPalette(),
                            time = remember(systemStatus.formattedTime) { LocalTime.now() },
                            date = remember(systemStatus.formattedDate) { java.time.LocalDate.now() },
                            timeFormat = draft.clockTimeFormat,
                            showSeconds = draft.showSeconds,
                            showDate = draft.showDate,
                            showNumerals = draft.analogShowNumerals,
                            isHero = true,
                            modifier = Modifier.padding(10.dp)
                        )
                    } else when (draft.visualMode) {
                        ScreensaverVisualMode.ANALOG_CLOCK -> AnalogScreensaverClock(
                            systemStatus = systemStatus,
                            ssPalette = ssPalette,
                            currentSecond = previewSec,
                            showSeconds = draft.showSeconds,
                            showDate = draft.showDate,
                            showNumerals = draft.analogShowNumerals,
                            dialSize = 112.dp,
                            tapToExitEnabled = false
                        )

                        ScreensaverVisualMode.MINIMALIST_CLOCK -> MinimalistScreensaverClock(
                            systemStatus = systemStatus,
                            ssPalette = ssPalette,
                            currentSecond = previewSec,
                            showSeconds = draft.showSeconds,
                            showDate = draft.showDate,
                            clockFontSp = 40f,
                            tapToExitEnabled = false
                        )

                        ScreensaverVisualMode.PHOTO_SHOWCASE -> PhotoScreensaverLayout(
                            systemStatus = systemStatus,
                            ssPalette = ssPalette,
                            currentSecond = previewSec,
                            showSeconds = draft.showSeconds,
                            showDate = draft.showDate,
                            showClockOverlay = draft.photoClockOverlay,
                            vehicleLabel = vehicleLabel,
                            tapToExitEnabled = false
                        )

                        ScreensaverVisualMode.CLASSIC_DIGITAL -> Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = systemStatus.formattedTime,
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = ssPalette.clockColor,
                                maxLines = 1
                            )
                            if (draft.showDate && systemStatus.formattedDate.isNotBlank()) {
                                Text(
                                    text = systemStatus.formattedDate,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ssPalette.secondaryText
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = draft.digitalClockStyle.displayName,
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                                color = ssPalette.accent
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.Black.copy(alpha = 0.45f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = "Tap to preview fullscreen",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScreensaverControlsContent(
    draft: ScreensaverStudioConfig,
    hasCustomPhotoFile: Boolean,
    onUpdateDraft: (ScreensaverStudioConfig) -> Unit,
    onChoosePhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
    onOpenClockCollection: (() -> Unit)? = null
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    // 1. Style selector
    OemPanelCard(cornerRadius = 16.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Screensaver Style",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
                if (onOpenClockCollection != null) {
                    OutlinedButton(
                        onClick = {
                            playUiClick()
                            onOpenClockCollection()
                        },
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.accent),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("studio_open_clock_collection_button")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaVehicleMediaGlyphs.clock(filled = false),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.clock_collection_open_short), maxLines = 1)
                    }
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ScreensaverVisualMode.entries.forEach { mode ->
                    val selected = !draft.clockCollectionEnabled && draft.visualMode == mode
                    FilterChip(
                        selected = selected,
                        onClick = {
                            playUiClick()
                            onUpdateDraft(draft.copy(visualMode = mode, useClockGalleryFace = false, clockCollectionEnabled = false))
                        },
                        label = { Text(mode.displayName, maxLines = 1) },
                        colors = studioChipColors(palette),
                        border = studioChipBorder(selected, palette),
                        modifier = Modifier.testTag("studio_mode_${mode.key}")
                    )
                }
            }

            if (draft.visualMode == ScreensaverVisualMode.CLASSIC_DIGITAL) {
                Text(
                    text = "Digital Clock Face",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DynamicClockStyle.entries.forEach { style ->
                        val selected = draft.digitalClockStyle == style
                        FilterChip(
                            selected = selected,
                            onClick = {
                                playUiClick()
                                onUpdateDraft(draft.copy(digitalClockStyle = style, useClockGalleryFace = false))
                            },
                            label = { Text(style.displayName, maxLines = 1) },
                            colors = studioChipColors(palette),
                            border = studioChipBorder(selected, palette),
                            modifier = Modifier.testTag("studio_clock_${style.key}")
                        )
                    }
                }
            }

            if (draft.visualMode == ScreensaverVisualMode.ANALOG_CLOCK) {
                StudioSwitchRow(
                    title = "Show Cardinal Numerals (12, 3, 6, 9)",
                    subtitle = "Hide for a cleaner minimalist watch dial",
                    checked = draft.analogShowNumerals,
                    onCheckedChange = { onUpdateDraft(draft.copy(analogShowNumerals = it)) },
                    testTag = "studio_analog_numerals_switch"
                )
            }

            if (draft.visualMode == ScreensaverVisualMode.PHOTO_SHOWCASE) {
                StudioSwitchRow(
                    title = "Show Floating Clock Badge",
                    subtitle = "Display time and date over the photo frame",
                    checked = draft.photoClockOverlay,
                    onCheckedChange = { onUpdateDraft(draft.copy(photoClockOverlay = it)) },
                    testTag = "studio_photo_clock_switch"
                )
            }

            Text(
                text = stringResource(R.string.clock_collection_title),
                style = MaterialTheme.typography.labelLarge,
                color = palette.textSecondary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AutoDeckClockDesign.entries.forEach { design ->
                    val selected = draft.clockCollectionEnabled && draft.defaultClockDesign == design
                    FilterChip(
                        selected = selected,
                        onClick = {
                            playUiClick()
                            onUpdateDraft(
                                draft.copy(
                                    defaultClockDesign = design,
                                    clockCollectionEnabled = true,
                                    useClockGalleryFace = false
                                )
                            )
                        },
                        label = { Text(design.displayName, maxLines = 1) },
                        colors = studioChipColors(palette),
                        border = studioChipBorder(selected, palette),
                        modifier = Modifier.testTag("studio_collection_${design.key}")
                    )
                }
            }

            StudioSwitchRow(
                title = "Use Clock Gallery Face",
                subtitle = "Overrides style with your selected 21-face Clock Gallery dial",
                checked = draft.useClockGalleryFace,
                onCheckedChange = { onUpdateDraft(draft.copy(useClockGalleryFace = it)) },
                testTag = "studio_use_gallery_switch"
            )
        }
    }

    // 2. Backgrounds & Zero-Permission Photo Picker
    OemPanelCard(cornerRadius = 16.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Background & Photo",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ScreensaverBackgroundStyle.entries.forEach { bg ->
                    val selected = draft.backgroundStyle == bg
                    FilterChip(
                        selected = selected,
                        onClick = {
                            playUiClick()
                            onUpdateDraft(draft.copy(backgroundStyle = bg))
                        },
                        label = { Text(bg.displayName, maxLines = 1) },
                        colors = studioChipColors(palette),
                        border = studioChipBorder(selected, palette),
                        modifier = Modifier.testTag("studio_bg_${bg.key}")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onChoosePhoto()
                    },
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.accent),
                    modifier = Modifier.testTag("studio_pick_photo_button")
                ) {
                    Text(
                        text = if (hasCustomPhotoFile) "Change Photo" else "Choose Photo",
                        maxLines = 1
                    )
                }
                if (hasCustomPhotoFile) {
                    TextButton(
                        onClick = {
                            playUiClick()
                            onRemovePhoto()
                        },
                        modifier = Modifier.testTag("studio_remove_photo_button")
                    ) {
                        Text("Remove Photo", color = palette.textSecondary)
                    }
                }
            }
            Text(
                text = if (hasCustomPhotoFile) {
                    "Offline photo saved inside AutoDeck storage (no broad storage permission required)."
                } else {
                    "No custom photo selected yet. Pick one using Android Photo Picker — otherwise Photo Frame falls back to Creta Backdrop."
                },
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Background Dim",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "${draft.photoDimPercent}%",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.accent
                    )
                }
                Slider(
                    value = draft.photoDimPercent.toFloat(),
                    onValueChange = { onUpdateDraft(draft.copy(photoDimPercent = it.roundToInt())) },
                    valueRange = 0f..80f,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.accent,
                        activeTrackColor = palette.accent,
                        inactiveTrackColor = palette.panelElevated
                    ),
                    modifier = Modifier.testTag("studio_photo_dim_slider")
                )
            }
        }
    }

    // 3. Day / Night appearance
    OemPanelCard(cornerRadius = 16.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Day & Night Appearance",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ScreensaverAppearanceMode.entries.forEach { mode ->
                    val selected = draft.appearanceMode == mode
                    FilterChip(
                        selected = selected,
                        onClick = {
                            playUiClick()
                            onUpdateDraft(draft.copy(appearanceMode = mode))
                        },
                        label = { Text(mode.displayName, maxLines = 1) },
                        colors = studioChipColors(palette),
                        border = studioChipBorder(selected, palette),
                        modifier = Modifier.testTag("studio_appearance_${mode.key}")
                    )
                }
            }
            Text(
                text = "Night uses low-glare dark surfaces for night driving; Day uses warm high-contrast tones.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
    }

    // 4. Inactivity timer
    OemPanelCard(cornerRadius = 16.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Inactivity Timer",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ScreensaverInactivityTimeout.entries.forEach { timeout ->
                    val selected = draft.inactivityTimeout == timeout
                    FilterChip(
                        selected = selected,
                        onClick = {
                            playUiClick()
                            onUpdateDraft(draft.copy(inactivityTimeout = timeout))
                        },
                        label = { Text(timeout.label, maxLines = 1) },
                        colors = studioChipColors(palette),
                        border = studioChipBorder(selected, palette),
                        modifier = Modifier.testTag("studio_timeout_${timeout.key}")
                    )
                }
            }
            Text(
                text = "Starts the screensaver automatically while AutoDeck is idle on Home. Paused during fullscreen video and respects Android OS screen-off timeout. Power button still launches screensaver manually anytime.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
    }

    // 5. Display & Power behaviour switches
    OemPanelCard(cornerRadius = 16.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Display & Behaviour",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )
            StudioSwitchRow(
                title = "Show Seconds",
                subtitle = "Step once per second to stay lightweight on Android 10",
                checked = draft.showSeconds,
                onCheckedChange = { onUpdateDraft(draft.copy(showSeconds = it)) },
                testTag = "studio_seconds_switch"
            )
            StudioSwitchRow(
                title = "Show Date",
                subtitle = "Display today's date alongside the clock",
                checked = draft.showDate,
                onCheckedChange = { onUpdateDraft(draft.copy(showDate = it)) },
                testTag = "studio_date_switch"
            )
            StudioSwitchRow(
                title = "Tap Anywhere to Exit",
                subtitle = "Quickly return to AutoDeck; Return button always stays available",
                checked = draft.tapToExitEnabled,
                onCheckedChange = { onUpdateDraft(draft.copy(tapToExitEnabled = it)) },
                testTag = "studio_tap_exit_switch"
            )
            StudioSwitchRow(
                title = "Subtle Burn-In Shift",
                subtitle = "Gently shifts clock position each minute for screen longevity",
                checked = draft.enableSubtleBurnInShift,
                onCheckedChange = { onUpdateDraft(draft.copy(enableSubtleBurnInShift = it)) },
                testTag = "studio_burn_in_switch"
            )
            StudioSwitchRow(
                title = "Keep Screen Awake in Screensaver",
                subtitle = "Uses Android FLAG_KEEP_SCREEN_ON only while screensaver is open",
                checked = draft.keepScreenAwakeInScreensaver,
                onCheckedChange = { onUpdateDraft(draft.copy(keepScreenAwakeInScreensaver = it)) },
                testTag = "studio_keep_awake_switch"
            )
        }
    }
}

@Composable
private fun StudioStatusSummaryCard(
    draft: ScreensaverStudioConfig,
    hasCustomPhotoFile: Boolean,
    onOpenAndroidDisplaySettings: () -> Unit,
    onResetClick: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    OemPanelCard(cornerRadius = 16.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Power & Android Limits",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )
            Text(
                text = "AutoDeck keeps the top-bar Power button screensaver active. It cannot override Android hardware power-off, OEM screen-lock, or head-unit ACC sleep.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
            Text(
                text = "Custom Photo: ${if (hasCustomPhotoFile) "Ready offline" else "None selected"} • Timer: ${draft.inactivityTimeout.label}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onOpenAndroidDisplaySettings()
                    },
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier.testTag("studio_display_settings_button")
                ) {
                    Text("Display Settings", maxLines = 1)
                }
                TextButton(
                    onClick = {
                        playUiClick()
                        onResetClick()
                    },
                    modifier = Modifier.testTag("screensaver_studio_reset_button")
                ) {
                    Text("Restore Defaults", color = palette.textSecondary)
                }
            }
        }
    }
}

@Composable
private fun StudioSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = palette.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = palette.accent,
                uncheckedThumbColor = palette.textSecondary,
                uncheckedTrackColor = palette.panelElevated,
                uncheckedBorderColor = palette.borderSubtle
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun studioChipColors(palette: com.example.ui.theme.AutoDeckPalette) =
    FilterChipDefaults.filterChipColors(
        selectedContainerColor = palette.accentContainer,
        selectedLabelColor = palette.textPrimary,
        containerColor = palette.panelElevated.copy(alpha = 0.55f),
        labelColor = palette.textSecondary
    )

@Composable
private fun studioChipBorder(selected: Boolean, palette: com.example.ui.theme.AutoDeckPalette) =
    FilterChipDefaults.filterChipBorder(
        enabled = true,
        selected = selected,
        borderColor = palette.borderSubtle,
        selectedBorderColor = palette.accent
    )
