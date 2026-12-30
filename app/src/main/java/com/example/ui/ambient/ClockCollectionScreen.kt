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
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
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
import com.example.ui.theme.AutoDeckPalette
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground
import com.example.ui.widgets.ClockGalleryConfig
import com.example.widgets.WidgetWeatherSnapshot
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.roundToInt

/**
 * Dedicated AutoDeck Clock Collection studio integrated with Screensaver Studio.
 * Offers 6 flagship faces (Classic Analog, Minimal Analog, Premium Analog, Digital, Flip Clock,
 * Automotive Clock), separate Day & Night appearances, customizable backgrounds, 12h/24h format,
 * optional seconds, default clock selection, and full-screen screensaver mode.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClockCollectionScreen(
    savedConfig: ScreensaverStudioConfig,
    systemStatus: SystemStatusState,
    vehicleLabel: String,
    clockGalleryConfig: ClockGalleryConfig?,
    weatherSnapshot: WidgetWeatherSnapshot,
    onSaveConfig: (ScreensaverStudioConfig) -> Unit,
    onImportPhoto: (Uri, (String) -> Unit) -> Unit,
    onClearPhoto: () -> Unit,
    onOpenScreensaverStudio: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    var draft by remember(savedConfig) { mutableStateOf(savedConfig.sanitized()) }
    var previewDesign by remember(savedConfig.defaultClockDesign) { mutableStateOf(savedConfig.defaultClockDesign) }
    var showFullScreen by rememberSaveable { mutableStateOf(false) }

    // Lightweight 1-second local clock ticker for live accurate previews
    var liveTime by remember { mutableStateOf(LocalTime.now()) }
    var liveDate by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(Unit) {
        while (isActive) {
            liveTime = LocalTime.now()
            liveDate = LocalDate.now()
            delay(1000L)
        }
    }

    val activeAppearance = remember(draft.appearanceMode, draft.dayClockAppearance, draft.nightClockAppearance, palette) {
        draft.resolveClockAppearance(palette)
    }
    val activeClockPalette = remember(activeAppearance) { activeAppearance.toPalette() }
    val previewSsPalette = remember(draft, palette) {
        draft.copy(clockCollectionEnabled = true).resolveThemePalette(palette)
    }
    val hasCustomPhotoFile = remember(draft.customPhotoPath) {
        draft.customPhotoPath.isNotBlank() && File(draft.customPhotoPath).exists()
    }
    val hasUnsavedChanges = draft != savedConfig.sanitized()

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onImportPhoto(uri) { importedPath ->
                val updated = draft.copy(
                    customPhotoPath = importedPath,
                    backgroundStyle = ScreensaverBackgroundStyle.CUSTOM_PHOTO,
                    clockCollectionEnabled = true
                )
                draft = updated
                onSaveConfig(updated.sanitized())
            }
        }
    }

    BackHandler(enabled = !showFullScreen, onBack = onBack)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .testTag("clock_collection_screen")
    ) {
        ThemeDecorativeBackground(palette = palette, intensity = 0.45f)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                .navigationBarsPadding()
        ) {
            // Header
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
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("clock_collection_back_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                        contentDescription = stringResource(R.string.cd_back),
                        tint = palette.textPrimary
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.clock_collection_title),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = palette.accent.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .semantics(mergeDescendants = true) {}
                                .testTag("clock_collection_default_badge")
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.clock_collection_default_chip,
                                    draft.defaultClockDesign.shortLabel
                                ),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.accent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Text(
                        text = "${draft.clockTimeFormat.label} • Day: ${draft.dayClockAppearance.displayName} • Night: ${draft.nightClockAppearance.displayName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onOpenScreensaverStudio()
                    },
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("clock_collection_open_screensaver_studio")
                ) {
                    Text(stringResource(R.string.clock_collection_screensaver_studio), maxLines = 1)
                }

                OutlinedButton(
                    onClick = {
                        playUiClick()
                        showFullScreen = true
                    },
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.accent),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("clock_collection_fullscreen_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.expand(),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.clock_collection_fullscreen), maxLines = 1)
                }

                Button(
                    onClick = {
                        playUiClick()
                        val updated = draft.copy(clockCollectionEnabled = true, useClockGalleryFace = false).sanitized()
                        draft = updated
                        onSaveConfig(updated)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("clock_collection_save_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.check(),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (hasUnsavedChanges) stringResource(R.string.clock_collection_save) else stringResource(R.string.clock_collection_saved),
                        maxLines = 1
                    )
                }
            }

            OemHorizontalAccentDivider(modifier = Modifier.padding(horizontal = 16.dp))

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                val isWide = maxWidth >= 820.dp
                val heroContent: @Composable () -> Unit = {
                    ClockCollectionHeroPreviewCard(
                        design = previewDesign,
                        isDefault = draft.defaultClockDesign == previewDesign && draft.clockCollectionEnabled,
                        draft = draft,
                        activeAppearance = activeAppearance,
                        clockPalette = activeClockPalette,
                        ssPalette = previewSsPalette,
                        liveTime = liveTime,
                        liveDate = liveDate,
                        appPalette = palette,
                        onSetDefault = {
                            playUiClick()
                            val updated = draft.copy(
                                defaultClockDesign = previewDesign,
                                clockCollectionEnabled = true,
                                useClockGalleryFace = false
                            ).sanitized()
                            draft = updated
                            onSaveConfig(updated)
                        },
                        onEnterFullScreen = {
                            playUiClick()
                            showFullScreen = true
                        }
                    )
                }

                val controlsContent: @Composable () -> Unit = {
                    ClockDesignsGridCard(
                        selectedDesign = previewDesign,
                        defaultDesign = draft.defaultClockDesign,
                        isCollectionEnabled = draft.clockCollectionEnabled,
                        clockPalette = activeClockPalette,
                        time = liveTime,
                        date = liveDate,
                        timeFormat = draft.clockTimeFormat,
                        showSeconds = draft.showSeconds,
                        showNumerals = draft.analogShowNumerals,
                        appPalette = palette,
                        onSelectPreview = {
                            playUiClick()
                            previewDesign = it
                        },
                        onSetDefault = { design ->
                            playUiClick()
                            previewDesign = design
                            val updated = draft.copy(
                                defaultClockDesign = design,
                                clockCollectionEnabled = true,
                                useClockGalleryFace = false
                            ).sanitized()
                            draft = updated
                            onSaveConfig(updated)
                        }
                    )

                    ClockFormatAndDisplayCard(
                        draft = draft,
                        appPalette = palette,
                        onUpdateDraft = { draft = it }
                    )

                    ClockDayNightAppearanceCard(
                        draft = draft,
                        appPalette = palette,
                        onUpdateDraft = { draft = it }
                    )

                    ClockBackgroundCard(
                        draft = draft,
                        hasCustomPhotoFile = hasCustomPhotoFile,
                        appPalette = palette,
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
                        }
                    )
                }

                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(0.45f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            heroContent()
                        }
                        Column(
                            modifier = Modifier
                                .weight(0.55f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            controlsContent()
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        heroContent()
                        controlsContent()
                    }
                }
            }
        }

        // Full-screen screensaver mode integrated with AmbientModeOverlay
        AnimatedVisibility(
            visible = showFullScreen,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            AmbientModeOverlay(
                systemStatus = systemStatus,
                onBackToHome = { showFullScreen = false },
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
                studioConfig = draft.copy(
                    clockCollectionEnabled = true,
                    useClockGalleryFace = false,
                    defaultClockDesign = previewDesign
                ),
                onSelectClockDesign = { next ->
                    previewDesign = next
                    draft = draft.copy(defaultClockDesign = next, clockCollectionEnabled = true)
                },
                onOpenScreensaverStudio = {
                    showFullScreen = false
                    onOpenScreensaverStudio()
                }
            )
        }
    }
}

@Composable
private fun ClockCollectionHeroPreviewCard(
    design: AutoDeckClockDesign,
    isDefault: Boolean,
    draft: ScreensaverStudioConfig,
    activeAppearance: ClockAppearanceStyle,
    clockPalette: ClockAppearancePalette,
    ssPalette: ScreensaverThemePalette,
    liveTime: LocalTime,
    liveDate: LocalDate,
    appPalette: AutoDeckPalette,
    onSetDefault: () -> Unit,
    onEnterFullScreen: () -> Unit
) {
    OemPanelCard(
        cornerRadius = 20.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("clock_collection_hero_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = design.displayName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = appPalette.textPrimary
                    )
                    Text(
                        text = design.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = appPalette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "${if (activeAppearance.isDayStyle) "Day" else "Night"} • ${activeAppearance.displayName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = appPalette.accent
                )
            }

            Surface(
                onClick = onEnterFullScreen,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, appPalette.borderSubtle),
                color = clockPalette.bgTop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f)
                    .clip(RoundedCornerShape(16.dp))
                    .testTag("clock_collection_hero_preview")
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    ScreensaverBackdropLayer(
                        studioConfig = draft.copy(clockCollectionEnabled = true),
                        ssPalette = ssPalette,
                        appPalette = appPalette
                    )
                    AutoDeckClockFace(
                        design = design,
                        appearancePalette = clockPalette,
                        time = liveTime,
                        date = liveDate,
                        timeFormat = draft.clockTimeFormat,
                        showSeconds = draft.showSeconds,
                        showDate = draft.showDate,
                        showNumerals = draft.analogShowNumerals,
                        isHero = true,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onSetDefault,
                    enabled = !isDefault,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = appPalette.accent,
                        contentColor = appPalette.onAccent,
                        disabledContainerColor = appPalette.statusGreen.copy(alpha = 0.18f),
                        disabledContentColor = appPalette.statusGreen
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("clock_collection_hero_set_default")
                ) {
                    Icon(
                        imageVector = if (isDefault) AutoDeckKiaNavGlyphs.check() else AutoDeckKiaNavGlyphs.star(filled = true),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isDefault) {
                            stringResource(R.string.clock_collection_is_default)
                        } else {
                            stringResource(R.string.clock_collection_set_default)
                        },
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = onEnterFullScreen,
                    border = BorderStroke(1.dp, appPalette.accent.copy(alpha = 0.55f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = appPalette.accent),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("clock_collection_hero_fullscreen")
                ) {
                    Text(stringResource(R.string.clock_collection_launch_saver), maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun ClockDesignsGridCard(
    selectedDesign: AutoDeckClockDesign,
    defaultDesign: AutoDeckClockDesign,
    isCollectionEnabled: Boolean,
    clockPalette: ClockAppearancePalette,
    time: LocalTime,
    date: LocalDate,
    timeFormat: ClockTimeFormat,
    showSeconds: Boolean,
    showNumerals: Boolean,
    appPalette: AutoDeckPalette,
    onSelectPreview: (AutoDeckClockDesign) -> Unit,
    onSetDefault: (AutoDeckClockDesign) -> Unit
) {
    OemPanelCard(cornerRadius = 18.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.clock_collection_styles_header),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = appPalette.textPrimary
            )

            val rows = remember { AutoDeckClockDesign.entries.chunked(2) }
            rows.forEach { rowDesigns ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowDesigns.forEach { design ->
                        val isSelected = selectedDesign == design
                        val isDefault = isCollectionEnabled && defaultDesign == design
                        Surface(
                            onClick = { onSelectPreview(design) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) {
                                appPalette.accentContainer.copy(alpha = 0.45f)
                            } else {
                                appPalette.panelElevated.copy(alpha = 0.55f)
                            },
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) appPalette.accent else appPalette.borderSubtle
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("clock_design_card_${design.key}")
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(88.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(clockPalette.bgTop, clockPalette.bgBottom)
                                            )
                                        )
                                        .border(
                                            1.dp,
                                            clockPalette.dialBorder.copy(alpha = 0.4f),
                                            RoundedCornerShape(10.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AutoDeckClockFace(
                                        design = design,
                                        appearancePalette = clockPalette,
                                        time = time,
                                        date = date,
                                        timeFormat = timeFormat,
                                        showSeconds = showSeconds,
                                        showDate = false,
                                        showNumerals = showNumerals,
                                        isHero = false,
                                        modifier = Modifier.padding(6.dp)
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = design.displayName,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = appPalette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (isDefault) "Default Clock" else design.shortLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isDefault) appPalette.statusGreen else appPalette.textSecondary,
                                            maxLines = 1
                                        )
                                    }
                                    IconButton(
                                        onClick = { onSetDefault(design) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("clock_set_default_${design.key}")
                                    ) {
                                        Icon(
                                            imageVector = AutoDeckKiaNavGlyphs.star(filled = isDefault),
                                            contentDescription = "Set ${design.displayName} as default",
                                            tint = if (isDefault) appPalette.accent else appPalette.textSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClockFormatAndDisplayCard(
    draft: ScreensaverStudioConfig,
    appPalette: AutoDeckPalette,
    onUpdateDraft: (ScreensaverStudioConfig) -> Unit
) {
    val playUiClick = LocalUiSoundFeedback.current
    OemPanelCard(cornerRadius = 16.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.clock_collection_format_header),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = appPalette.textPrimary
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ClockTimeFormat.entries.forEach { fmt ->
                    val selected = draft.clockTimeFormat == fmt
                    FilterChip(
                        selected = selected,
                        onClick = {
                            playUiClick()
                            onUpdateDraft(draft.copy(clockTimeFormat = fmt))
                        },
                        label = { Text(fmt.label, maxLines = 1) },
                        colors = collectionChipColors(appPalette),
                        border = collectionChipBorder(selected, appPalette),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("clock_format_${fmt.key}")
                    )
                }
            }

            CollectionSwitchRow(
                title = stringResource(R.string.clock_collection_show_seconds),
                subtitle = stringResource(R.string.clock_collection_show_seconds_desc),
                checked = draft.showSeconds,
                onCheckedChange = { onUpdateDraft(draft.copy(showSeconds = it)) },
                testTag = "clock_collection_seconds_switch",
                appPalette = appPalette
            )
            CollectionSwitchRow(
                title = stringResource(R.string.clock_collection_show_date),
                subtitle = stringResource(R.string.clock_collection_show_date_desc),
                checked = draft.showDate,
                onCheckedChange = { onUpdateDraft(draft.copy(showDate = it)) },
                testTag = "clock_collection_date_switch",
                appPalette = appPalette
            )
            CollectionSwitchRow(
                title = stringResource(R.string.clock_collection_show_numerals),
                subtitle = stringResource(R.string.clock_collection_show_numerals_desc),
                checked = draft.analogShowNumerals,
                onCheckedChange = { onUpdateDraft(draft.copy(analogShowNumerals = it)) },
                testTag = "clock_collection_numerals_switch",
                appPalette = appPalette
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClockDayNightAppearanceCard(
    draft: ScreensaverStudioConfig,
    appPalette: AutoDeckPalette,
    onUpdateDraft: (ScreensaverStudioConfig) -> Unit
) {
    val playUiClick = LocalUiSoundFeedback.current
    OemPanelCard(cornerRadius = 16.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.clock_collection_day_night_header),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = appPalette.textPrimary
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
                        colors = collectionChipColors(appPalette),
                        border = collectionChipBorder(selected, appPalette),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("clock_appearance_mode_${mode.key}")
                    )
                }
            }

            Text(
                text = stringResource(R.string.clock_collection_day_label),
                style = MaterialTheme.typography.labelLarge,
                color = appPalette.textSecondary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ClockAppearanceStyle.dayStyles.forEach { style ->
                    val selected = draft.dayClockAppearance == style
                    AppearanceSwatchChip(
                        style = style,
                        selected = selected,
                        appPalette = appPalette,
                        testTag = "clock_day_style_${style.key}",
                        onClick = {
                            playUiClick()
                            onUpdateDraft(draft.copy(dayClockAppearance = style, appearanceMode = ScreensaverAppearanceMode.DAY))
                        }
                    )
                }
            }

            Text(
                text = stringResource(R.string.clock_collection_night_label),
                style = MaterialTheme.typography.labelLarge,
                color = appPalette.textSecondary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ClockAppearanceStyle.nightStyles.forEach { style ->
                    val selected = draft.nightClockAppearance == style
                    AppearanceSwatchChip(
                        style = style,
                        selected = selected,
                        appPalette = appPalette,
                        testTag = "clock_night_style_${style.key}",
                        onClick = {
                            playUiClick()
                            onUpdateDraft(draft.copy(nightClockAppearance = style, appearanceMode = ScreensaverAppearanceMode.NIGHT))
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AppearanceSwatchChip(
    style: ClockAppearanceStyle,
    selected: Boolean,
    appPalette: AutoDeckPalette,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selected) appPalette.accentContainer else appPalette.panelElevated.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, if (selected) appPalette.accent else appPalette.borderSubtle),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(Color(style.swatchHex))
                    .border(2.dp, Color(style.accentHex), CircleShape)
            )
            Text(
                text = style.displayName,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = if (selected) appPalette.textPrimary else appPalette.textSecondary,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClockBackgroundCard(
    draft: ScreensaverStudioConfig,
    hasCustomPhotoFile: Boolean,
    appPalette: AutoDeckPalette,
    onUpdateDraft: (ScreensaverStudioConfig) -> Unit,
    onChoosePhoto: () -> Unit,
    onRemovePhoto: () -> Unit
) {
    val playUiClick = LocalUiSoundFeedback.current
    OemPanelCard(cornerRadius = 16.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.clock_collection_background_header),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = appPalette.textPrimary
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
                        colors = collectionChipColors(appPalette),
                        border = collectionChipBorder(selected, appPalette),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("clock_bg_${bg.key}")
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onChoosePhoto()
                    },
                    border = BorderStroke(1.dp, appPalette.accent.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = appPalette.accent),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("clock_collection_pick_photo")
                ) {
                    Text(if (hasCustomPhotoFile) "Change Photo" else "Choose Photo", maxLines = 1)
                }
                if (hasCustomPhotoFile) {
                    TextButton(
                        onClick = {
                            playUiClick()
                            onRemovePhoto()
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("Remove", color = appPalette.textSecondary)
                    }
                }
            }

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Background Dim",
                        style = MaterialTheme.typography.labelLarge,
                        color = appPalette.textPrimary
                    )
                    Text(
                        text = "${draft.photoDimPercent}%",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = appPalette.accent
                    )
                }
                Slider(
                    value = draft.photoDimPercent.toFloat(),
                    onValueChange = { onUpdateDraft(draft.copy(photoDimPercent = it.roundToInt())) },
                    valueRange = 0f..80f,
                    colors = SliderDefaults.colors(
                        thumbColor = appPalette.accent,
                        activeTrackColor = appPalette.accent,
                        inactiveTrackColor = appPalette.panelElevated
                    ),
                    modifier = Modifier.testTag("clock_collection_dim_slider")
                )
            }
        }
    }
}

@Composable
private fun CollectionSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    appPalette: AutoDeckPalette
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = appPalette.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = appPalette.textSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = appPalette.onAccent,
                checkedTrackColor = appPalette.accent,
                uncheckedThumbColor = appPalette.textSecondary,
                uncheckedTrackColor = appPalette.panelElevated,
                uncheckedBorderColor = appPalette.borderSubtle
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun collectionChipColors(palette: AutoDeckPalette) =
    FilterChipDefaults.filterChipColors(
        selectedContainerColor = palette.accentContainer,
        selectedLabelColor = palette.textPrimary,
        containerColor = palette.panelElevated.copy(alpha = 0.55f),
        labelColor = palette.textSecondary
    )

@Composable
private fun collectionChipBorder(selected: Boolean, palette: AutoDeckPalette) =
    FilterChipDefaults.filterChipBorder(
        enabled = true,
        selected = selected,
        borderColor = palette.borderSubtle,
        selectedBorderColor = palette.accent
    )
