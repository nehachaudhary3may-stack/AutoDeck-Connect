package com.example.ui.theme

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs

@Composable
fun AmbientThemeStudioScreen(
    currentThemeId: AutoDeckThemeId,
    customThemeColors: CustomThemeColors,
    studioConfig: AmbientThemeStudioConfig,
    formattedTime: String,
    onApplyConfig: (AmbientThemeStudioConfig, AutoDeckThemeId) -> Unit,
    onSaveCustomPreset: (AmbientPreset) -> Unit,
    onDeleteCustomPreset: (String) -> Unit,
    onApplyPreset: (AmbientPreset) -> Unit,
    onRestoreDefaults: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    var draft by remember(studioConfig) { mutableStateOf(studioConfig.sanitized()) }
    var draftThemeId by remember(currentThemeId) { mutableStateOf(currentThemeId) }
    var previewAppearance by remember(studioConfig.preferredAppearance) {
        mutableStateOf(studioConfig.preferredAppearance)
    }

    var showSavePresetDialog by remember { mutableStateOf(false) }
    var showRestoreDialog by remember { mutableStateOf(false) }
    var pendingDeletePreset by remember { mutableStateOf<AmbientPreset?>(null) }

    val previewThemeId = when (previewAppearance) {
        AmbientAppearanceMode.DAY -> draft.dayThemeId
        AmbientAppearanceMode.NIGHT -> draft.nightThemeId
    }
    val previewBasePalette = remember(previewThemeId, customThemeColors) {
        AutoDeckThemeEngine.resolvePalette(previewThemeId, customThemeColors)
    }
    val previewPalette = remember(previewBasePalette, draft.activeAccentOption) {
        AmbientThemeStudioEngine.resolveEffectivePalette(previewBasePalette, draft)
    }

    val coreDayThemes = remember {
        listOf(AutoDeckThemeId.WHITE_MODE, AutoDeckThemeId.BEIGE)
    }
    val coreNightThemes = remember {
        listOf(
            AutoDeckThemeId.OBSIDIAN_COBALT,
            AutoDeckThemeId.GRAPHITE_BLACK,
            AutoDeckThemeId.MIDNIGHT_BLUE,
            AutoDeckThemeId.ORIGINAL_PURPLE,
            AutoDeckThemeId.VIOLET_MODE,
            AutoDeckThemeId.BURGUNDY
        )
    }

    BackHandler(onBack = onBack)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .testTag("ambient_theme_studio_screen")
    ) {
        ThemeDecorativeBackground(palette = palette, intensity = 0.72f)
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
                        .testTag("ambient_studio_back_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                        contentDescription = stringResource(R.string.cd_back),
                        tint = palette.iconPrimary
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.ambient_studio_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${draft.activeBackgroundStyle.label} • ${draft.activeEffectType.label} • ${draft.activeAccentOption.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { playUiClick(); showRestoreDialog = true },
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ambient_studio_restore_button")
                    ) {
                        Icon(AutoDeckKiaNavGlyphs.restore(), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Restore", maxLines = 1)
                    }

                    Button(
                        onClick = {
                            playUiClick()
                            val targetTheme = when (previewAppearance) {
                                AmbientAppearanceMode.DAY -> draft.dayThemeId
                                AmbientAppearanceMode.NIGHT -> draft.nightThemeId
                            }
                            draftThemeId = targetTheme
                            onApplyConfig(draft.copy(preferredAppearance = previewAppearance).sanitized(), targetTheme)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ambient_studio_apply_button")
                    ) {
                        Icon(AutoDeckKiaNavGlyphs.check(), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Apply", maxLines = 1)
                    }
                }
            }

            OemHorizontalAccentDivider()

            val previewContent: @Composable (Modifier) -> Unit = { mod ->
                AmbientLivePreviewCard(
                    previewPalette = previewPalette,
                    previewThemeName = previewThemeId.displayName,
                    draftConfig = draft,
                    appearance = previewAppearance,
                    formattedTime = formattedTime,
                    onSelectAppearance = { mode ->
                        previewAppearance = mode
                        draft = draft.copy(preferredAppearance = mode)
                        draftThemeId = if (mode == AmbientAppearanceMode.DAY) draft.dayThemeId else draft.nightThemeId
                    },
                    onSavePresetClick = { showSavePresetDialog = true },
                    modifier = mod
                )
            }

            val controlsContent: @Composable (Modifier) -> Unit = { mod ->
                Column(
                    modifier = mod.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Base Day / Night Theme Selection
                    StudioSectionCard(title = "${previewAppearance.label} Base Theme") {
                        val themeList = if (previewAppearance == AmbientAppearanceMode.DAY) coreDayThemes else coreNightThemes
                        val selectedTheme = if (previewAppearance == AmbientAppearanceMode.DAY) draft.dayThemeId else draft.nightThemeId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            themeList.forEach { tId ->
                                FilterChip(
                                    selected = selectedTheme == tId,
                                    onClick = {
                                        playUiClick()
                                        draft = if (previewAppearance == AmbientAppearanceMode.DAY) {
                                            draft.copy(dayThemeId = tId, activePresetId = null)
                                        } else {
                                            draft.copy(nightThemeId = tId, activePresetId = null)
                                        }
                                        draftThemeId = tId
                                    },
                                    label = { Text(tId.displayName, maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = palette.accentContainer,
                                        selectedLabelColor = palette.accent
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("ambient_base_theme_${tId.key}")
                                )
                            }
                        }
                    }

                    // Background Styles
                    StudioSectionCard(title = "Background Style") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AmbientBackgroundStyle.entries.forEach { style ->
                                val selected = draft.activeBackgroundStyle == style
                                Surface(
                                    onClick = {
                                        playUiClick()
                                        draft = draft.copy(activeBackgroundStyle = style, activePresetId = null)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) palette.accentContainer else palette.panelElevated,
                                    border = BorderStroke(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) palette.accent else palette.borderSubtle
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .width(138.dp)
                                        .testTag("ambient_bg_${style.key}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = style.label,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = palette.textPrimary,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = style.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Accent Colours
                    StudioSectionCard(title = "Accent Colour") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AmbientAccentOption.entries.forEach { opt ->
                                val selected = draft.activeAccentOption == opt
                                val chipColor = opt.swatchColor ?: previewBasePalette.accent
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            playUiClick()
                                            draft = draft.copy(activeAccentOption = opt, activePresetId = null)
                                        }
                                        .padding(6.dp)
                                        .minimumInteractiveComponentSize()
                                        .testTag("ambient_accent_${opt.key}")
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = chipColor,
                                        border = BorderStroke(
                                            width = if (selected) 3.dp else 1.dp,
                                            color = if (selected) palette.textPrimary else palette.borderSubtle
                                        ),
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        if (selected) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = AutoDeckKiaNavGlyphs.check(),
                                                    contentDescription = "Selected",
                                                    tint = if (opt.lightOnAccent) palette.backgroundTop else palette.textPrimary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = opt.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) palette.accent else palette.textSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // Ambient Effects & Lightweight Animation Controls
                    StudioSectionCard(title = "Ambient Visual Effects") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AmbientEffectType.entries.forEach { effect ->
                                FilterChip(
                                    selected = draft.activeEffectType == effect,
                                    onClick = {
                                        playUiClick()
                                        draft = draft.copy(activeEffectType = effect, activePresetId = null)
                                    },
                                    label = { Text(effect.label, maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = palette.accentContainer,
                                        selectedLabelColor = palette.accent
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("ambient_effect_${effect.key}")
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Smooth Animations",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "Lightweight GPU-friendly loop (off = static low-power mode).",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                            }
                            Switch(
                                checked = draft.animationsEnabled,
                                onCheckedChange = {
                                    playUiClick()
                                    draft = draft.copy(animationsEnabled = it, activePresetId = null)
                                },
                                modifier = Modifier.testTag("ambient_animations_switch")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Effect Intensity", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                            Text(
                                "${draft.effectIntensityPercent}%",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = palette.accent
                            )
                        }
                        Slider(
                            value = draft.effectIntensityPercent.toFloat(),
                            onValueChange = { draft = draft.copy(effectIntensityPercent = it.toInt().coerceIn(10, 100), activePresetId = null) },
                            valueRange = 10f..100f,
                            colors = SliderDefaults.colors(
                                thumbColor = palette.accent,
                                activeTrackColor = palette.accent,
                                inactiveTrackColor = palette.sliderInactive
                            ),
                            modifier = Modifier.testTag("ambient_intensity_slider")
                        )

                        if (draft.animationsEnabled && draft.activeEffectType != AmbientEffectType.NONE) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Animation Speed", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                                Text(
                                    "${draft.glowSpeedPercent}%",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = palette.accent
                                )
                            }
                            Slider(
                                value = draft.glowSpeedPercent.toFloat(),
                                onValueChange = { draft = draft.copy(glowSpeedPercent = it.toInt().coerceIn(25, 150), activePresetId = null) },
                                valueRange = 25f..150f,
                                colors = SliderDefaults.colors(
                                    thumbColor = palette.accent,
                                    activeTrackColor = palette.accent,
                                    inactiveTrackColor = palette.sliderInactive
                                )
                            )
                        }
                    }

                    // Presets Library
                    StudioSectionCard(title = "Ambient Presets") {
                        Text("Built-In OEM Presets", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AmbientThemeStudioDefaults.builtInPresets.forEach { preset ->
                                PresetCardChip(
                                    preset = preset,
                                    isActive = draft.activePresetId == preset.id,
                                    onApply = {
                                        draft = draft.applyPreset(preset)
                                        previewAppearance = preset.appearanceMode
                                        draftThemeId = preset.themeId
                                        onApplyPreset(preset)
                                    },
                                    onDelete = null
                                )
                            }
                        }

                        if (draft.customPresets.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Your Saved Presets (${draft.customPresets.size})", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                draft.customPresets.forEach { preset ->
                                    PresetCardChip(
                                        preset = preset,
                                        isActive = draft.activePresetId == preset.id,
                                        onApply = {
                                            draft = draft.applyPreset(preset)
                                            previewAppearance = preset.appearanceMode
                                            draftThemeId = preset.themeId
                                            onApplyPreset(preset)
                                        },
                                        onDelete = { pendingDeletePreset = preset }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            if (isWide) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    previewContent(
                        Modifier
                            .weight(0.45f)
                            .fillMaxHeight()
                    )
                    controlsContent(
                        Modifier
                            .weight(0.55f)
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
                    previewContent(
                        Modifier
                            .fillMaxWidth()
                            .height(250.dp)
                    )
                    controlsContent(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                }
            }
        }
    }

    if (showSavePresetDialog) {
        SaveAmbientPresetDialog(
            defaultName = "${draft.activeAccentOption.label} ${previewAppearance.label}",
            onSave = { name ->
                val newPreset = draft.toPreset(
                    name = name,
                    themeId = if (previewAppearance == AmbientAppearanceMode.DAY) draft.dayThemeId else draft.nightThemeId
                )
                onSaveCustomPreset(newPreset)
                draft = draft.copy(
                    customPresets = (draft.customPresets + newPreset).take(16),
                    activePresetId = newPreset.id
                )
                showSavePresetDialog = false
            },
            onDismiss = { showSavePresetDialog = false }
        )
    }

    if (showRestoreDialog) {
        AlertDialog(
            onDismissRequest = { showRestoreDialog = false },
            containerColor = palette.panelMid,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            modifier = Modifier.testTag("ambient_restore_confirm_dialog"),
            title = { Text("Restore Default Ambient Style?") },
            text = { Text("Resets background style, accent colour, and visual effects back to defaults. Your saved custom presets will stay safe.") },
            confirmButton = {
                Button(
                    onClick = {
                        playUiClick()
                        onRestoreDefaults()
                        draft = AmbientThemeStudioConfig(customPresets = draft.customPresets)
                        previewAppearance = AmbientAppearanceMode.NIGHT
                        showRestoreDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("ambient_restore_confirm_button")
                ) { Text("Restore") }
            },
            dismissButton = {
                TextButton(
                    onClick = { showRestoreDialog = false },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) { Text("Cancel") }
            }
        )
    }

    pendingDeletePreset?.let { preset ->
        AlertDialog(
            onDismissRequest = { pendingDeletePreset = null },
            containerColor = palette.panelMid,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text("Delete Preset?") },
            text = { Text("Remove \"${preset.name}\" from your saved ambient presets?") },
            confirmButton = {
                Button(
                    onClick = {
                        playUiClick()
                        onDeleteCustomPreset(preset.id)
                        draft = draft.copy(
                            customPresets = draft.customPresets.filterNot { it.id == preset.id },
                            activePresetId = if (draft.activePresetId == preset.id) null else draft.activePresetId
                        )
                        pendingDeletePreset = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDeletePreset = null },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AmbientLivePreviewCard(
    previewPalette: AutoDeckPalette,
    previewThemeName: String,
    draftConfig: AmbientThemeStudioConfig,
    appearance: AmbientAppearanceMode,
    formattedTime: String,
    onSelectAppearance: (AmbientAppearanceMode) -> Unit,
    onSavePresetClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val playUiClick = LocalUiSoundFeedback.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = previewPalette.backgroundTop,
        border = BorderStroke(1.5.dp, previewPalette.accent.copy(alpha = 0.45f)),
        modifier = modifier.testTag("ambient_studio_live_preview")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(previewPalette.backgroundTop, previewPalette.backgroundBottom)))
        ) {
            AmbientEffectsCanvas(
                palette = previewPalette,
                config = draftConfig,
                alphaScale = 1f
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top preview header with Day / Night toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "LIVE PREVIEW • $previewThemeName",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = previewPalette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = appearance == AmbientAppearanceMode.DAY,
                            onClick = { playUiClick(); onSelectAppearance(AmbientAppearanceMode.DAY) },
                            label = { Text("Day", maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = previewPalette.accentContainer,
                                selectedLabelColor = previewPalette.accent
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("ambient_preview_day_button")
                        )
                        FilterChip(
                            selected = appearance == AmbientAppearanceMode.NIGHT,
                            onClick = { playUiClick(); onSelectAppearance(AmbientAppearanceMode.NIGHT) },
                            label = { Text("Night", maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = previewPalette.accentContainer,
                                selectedLabelColor = previewPalette.accent
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("ambient_preview_night_button")
                        )
                    }
                }

                // Miniature OEM cockpit card preview
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = previewPalette.panelMid.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, previewPalette.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = formattedTime.ifBlank { "10:24" },
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = previewPalette.textPrimary
                            )
                            Text(
                                text = "${draftConfig.activeBackgroundStyle.label} • ${draftConfig.activeEffectType.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = previewPalette.accent
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = previewPalette.accent,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = AutoDeckKiaVehicleMediaGlyphs.musicNote(),
                                    contentDescription = null,
                                    tint = previewPalette.onAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                // Bottom action strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (draftConfig.animationsEnabled) "Animated • ${draftConfig.effectIntensityPercent}%" else "Static • ${draftConfig.effectIntensityPercent}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = previewPalette.textSecondary
                    )
                    OutlinedButton(
                        onClick = { playUiClick(); onSavePresetClick() },
                        border = BorderStroke(1.dp, previewPalette.accent.copy(alpha = 0.7f)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ambient_save_preset_button")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.add(),
                            contentDescription = null,
                            tint = previewPalette.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Preset", color = previewPalette.textPrimary, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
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
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )
            content()
        }
    }
}

@Composable
private fun PresetCardChip(
    preset: AmbientPreset,
    isActive: Boolean,
    onApply: () -> Unit,
    onDelete: (() -> Unit)?
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val swatch = preset.accentOption.swatchColor ?: palette.accent

    Surface(
        onClick = { playUiClick(); onApply() },
        shape = RoundedCornerShape(14.dp),
        color = if (isActive) palette.accentContainer else palette.panelElevated,
        border = BorderStroke(
            width = if (isActive) 2.dp else 1.dp,
            color = if (isActive) palette.accent else palette.borderSubtle
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("ambient_preset_${preset.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(shape = CircleShape, color = swatch, modifier = Modifier.size(16.dp)) {}
            Column {
                Text(
                    text = preset.name,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1
                )
                Text(
                    text = "${preset.appearanceMode.label} • ${preset.effectType.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1
                )
            }
            if (onDelete != null) {
                IconButton(
                    onClick = { playUiClick(); onDelete() },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.delete(),
                        contentDescription = "Delete preset",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SaveAmbientPresetDialog(
    defaultName: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    var name by remember { mutableStateOf(defaultName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        modifier = Modifier.testTag("ambient_save_preset_dialog"),
        title = { Text("Save Ambient Preset") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(36) },
                label = { Text("Preset name") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ambient_preset_name_input")
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    playUiClick()
                    onSave(name.trim().ifBlank { defaultName })
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("ambient_preset_save_confirm_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) { Text("Cancel") }
        }
    )
}
