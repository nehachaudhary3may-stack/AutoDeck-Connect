package com.example.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.LauncherPreferences
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemPanelCard
import com.example.ui.theme.AutoDeckIconStyle
import com.example.ui.theme.AutoDeckThemeEngine
import com.example.ui.theme.AutoDeckThemeId
import com.example.ui.theme.CustomThemeColors
import com.example.ui.theme.LocalAutoDeckTheme
import kotlin.math.roundToInt

/**
 * Dedicated Theme Customization section embedded inside AutoDeck Settings.
 *
 * Features:
 * - Visual Theme Gallery for all 6 Permanent Themes + 4 Special Edition Themes
 * - Tap any theme to open a spacious Live Preview modal with matching icon pack suggestion and Apply / Cancel
 * - Custom Theme Editor with 7-slot color picker & live preview
 */
@Composable
fun ThemeCustomizationSection(
    preferences: LauncherPreferences,
    onApplyTheme: (AutoDeckThemeId, Boolean) -> Unit,
    onApplyCustomTheme: (CustomThemeColors) -> Unit,
    onImportWallpaper: (Uri) -> Unit = {},
    onClearWallpaper: () -> Unit = {},
    onWallpaperDimChange: (Int) -> Unit = {},
    onResetThemeToDefault: () -> Unit = {},
    onOpenThemeGallery: (() -> Unit)? = null
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    val wallpaperPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onImportWallpaper(uri)
        }
    }

    var previewingTheme by remember { mutableStateOf<AutoDeckThemeId?>(null) }
    var showCustomEditor by remember { mutableStateOf(false) }

    OemPanelCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_theme_customization_section"),
        cornerRadius = 16.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Section Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.palette(),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.settings_section_themes),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = stringResource(R.string.settings_themes_active_label, preferences.themeId.displayName),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        showCustomEditor = true
                    },
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("theme_open_custom_editor_button")
                ) {
                    Icon(AutoDeckKiaNavGlyphs.edit(), contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.theme_edit_custom_button), maxLines = 1)
                }
            }

            if (onOpenThemeGallery != null) {
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onOpenThemeGallery()
                    },
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("settings_open_theme_gallery_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.palette(filled = true),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.theme_gallery_open_cta),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // PRIMARY APPEARANCE MODES: WHITE MODE & VIOLET MODE
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf(AutoDeckThemeId.WHITE_MODE, AutoDeckThemeId.VIOLET_MODE).forEach { modeId ->
                    val modePalette = remember(modeId) { AutoDeckThemeEngine.resolvePalette(modeId) }
                    val isSelected = preferences.themeId == modeId
                    Surface(
                        color = modePalette.panelTop,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) palette.accent else palette.borderSubtle
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clickable {
                                playUiClick()
                                onApplyTheme(modeId, preferences.autoCoordinateIcons)
                            }
                            .testTag("appearance_mode_${modeId.key}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = modeId.displayName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = modePalette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (modeId == AutoDeckThemeId.WHITE_MODE) "Daytime minimal" else "Nighttime violet",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = modePalette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = AutoDeckKiaNavGlyphs.checkCircle(filled = true),
                                    contentDescription = "Active",
                                    tint = modePalette.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // PERMANENT THEMES GALLERY
            Text(
                text = stringResource(R.string.theme_group_permanent),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textSecondary
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AutoDeckThemeId.permanentThemes.forEach { themeId ->
                    ThemeGalleryCard(
                        themeId = themeId,
                        customColors = preferences.customThemeColors,
                        isApplied = preferences.themeId == themeId,
                        onClick = {
                            playUiClick()
                            if (themeId == AutoDeckThemeId.CUSTOM) {
                                showCustomEditor = true
                            } else {
                                previewingTheme = themeId
                            }
                        }
                    )
                }
            }

            // SPECIAL EDITION THEMES GALLERY
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.sparkles(),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(R.string.theme_group_special),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textSecondary
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AutoDeckThemeId.specialEditionThemes.forEach { themeId ->
                    ThemeGalleryCard(
                        themeId = themeId,
                        customColors = preferences.customThemeColors,
                        isApplied = preferences.themeId == themeId,
                        onClick = {
                            playUiClick()
                            previewingTheme = themeId
                        }
                    )
                }
            }

            Text(
                text = stringResource(R.string.theme_manual_switch_note),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )

            HorizontalDivider(color = palette.borderSubtle)

            // CUSTOM WALLPAPER PICKER + DIM SCRIM + RESET THEME
            val hasWallpaper = preferences.customWallpaperPath.isNotBlank()
            Surface(
                color = palette.panelElevated.copy(alpha = 0.60f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.image(),
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = stringResource(R.string.theme_wallpaper_title),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = stringResource(
                                        if (hasWallpaper) R.string.theme_wallpaper_active else R.string.theme_wallpaper_none
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    playUiClick()
                                    wallpaperPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("theme_choose_wallpaper_button")
                            ) {
                                Text(stringResource(R.string.theme_wallpaper_choose), maxLines = 1)
                            }
                            if (hasWallpaper) {
                                OutlinedButton(
                                    onClick = {
                                        playUiClick()
                                        onClearWallpaper()
                                    },
                                    border = BorderStroke(1.dp, palette.borderSubtle),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textSecondary),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("theme_clear_wallpaper_button")
                                ) {
                                    Icon(
                                        imageVector = AutoDeckKiaNavGlyphs.delete(),
                                        contentDescription = stringResource(R.string.theme_wallpaper_clear),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(stringResource(R.string.theme_wallpaper_clear), maxLines = 1)
                                }
                            }
                        }
                    }

                    if (hasWallpaper) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(R.string.theme_wallpaper_dim, preferences.wallpaperDimPercent),
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textSecondary
                            )
                            Slider(
                                value = preferences.wallpaperDimPercent.toFloat(),
                                onValueChange = { onWallpaperDimChange(it.roundToInt().coerceIn(0, 85)) },
                                valueRange = 0f..85f,
                                colors = SliderDefaults.colors(
                                    thumbColor = palette.accent,
                                    activeTrackColor = palette.accent,
                                    inactiveTrackColor = palette.sliderTrackBg
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("theme_wallpaper_dim_slider")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        OutlinedButton(
                            onClick = {
                                playUiClick()
                                onResetThemeToDefault()
                            },
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textSecondary),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("theme_reset_default_button")
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.restore(),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.theme_reset_default), maxLines = 1)
                        }
                    }
                }
            }
        }
    }

    // Live Theme Preview Modal with explicit Apply / Cancel buttons & matching icon pack suggestion
    previewingTheme?.let { candidateId ->
        ThemePreviewDialog(
            candidateThemeId = candidateId,
            customColors = preferences.customThemeColors,
            currentIconStyle = preferences.iconStyle,
            defaultApplySuggestedIcons = preferences.autoCoordinateIcons,
            isCurrentlyApplied = preferences.themeId == candidateId,
            onCancel = { previewingTheme = null },
            onApply = { applySuggestedIcons ->
                onApplyTheme(candidateId, applySuggestedIcons)
                previewingTheme = null
            }
        )
    }

    // Full Custom Theme Editor Dialog
    if (showCustomEditor) {
        CustomThemeEditorDialog(
            initialColors = preferences.customThemeColors,
            onCancel = { showCustomEditor = false },
            onApply = { customColors ->
                onApplyCustomTheme(customColors)
                showCustomEditor = false
            }
        )
    }
}

@Composable
private fun ThemeGalleryCard(
    themeId: AutoDeckThemeId,
    customColors: CustomThemeColors,
    isApplied: Boolean,
    onClick: () -> Unit
) {
    val activePalette = LocalAutoDeckTheme.current
    val previewPalette = remember(themeId, customColors) {
        AutoDeckThemeEngine.resolvePalette(themeId, customColors)
    }

    Column(
        modifier = Modifier
            .width(154.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(activePalette.panelElevated.copy(alpha = 0.65f))
            .border(
                BorderStroke(
                    width = if (isApplied) 2.dp else 1.dp,
                    color = if (isApplied) activePalette.accent else activePalette.borderSubtle
                ),
                RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(8.dp)
            .testTag("theme_card_${themeId.key}"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Mini visual preview thumbnail
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(74.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(previewPalette.backgroundTop, previewPalette.backgroundBottom)
                    )
                )
                .border(1.dp, previewPalette.borderSubtle, RoundedCornerShape(10.dp))
        ) {
            com.example.ui.theme.ThemeDecorativeBackground(
                palette = previewPalette,
                intensity = 1.1f,
                showWallpaper = false
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(7.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(24.dp)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(previewPalette.textPrimary.copy(alpha = 0.85f))
                    )
                    if (isApplied) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.checkCircle(filled = true),
                            contentDescription = null,
                            tint = previewPalette.accent,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(0.42f)
                            .fillMaxSize()
                            .clip(RoundedCornerShape(5.dp))
                            .background(previewPalette.panelTop)
                            .border(0.6.dp, previewPalette.borderSubtle, RoundedCornerShape(5.dp))
                    )
                    repeat(3) {
                        Box(
                            modifier = Modifier
                                .weight(0.19f)
                                .fillMaxSize()
                                .clip(RoundedCornerShape(5.dp))
                                .background(previewPalette.panelMid)
                                .border(0.6.dp, previewPalette.borderSubtle, RoundedCornerShape(5.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(previewPalette.accent.copy(alpha = 0.85f))
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(42.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(previewPalette.accent)
                    )
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(previewPalette.buttonSurface)
                            .border(0.8.dp, previewPalette.accent, CircleShape)
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = themeId.displayName,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = activePalette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = themeId.subtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = activePalette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ThemePreviewDialog(
    candidateThemeId: AutoDeckThemeId,
    customColors: CustomThemeColors,
    currentIconStyle: AutoDeckIconStyle,
    defaultApplySuggestedIcons: Boolean,
    isCurrentlyApplied: Boolean,
    onCancel: () -> Unit,
    onApply: (Boolean) -> Unit
) {
    val activePalette = LocalAutoDeckTheme.current
    val candidatePalette = remember(candidateThemeId, customColors) {
        AutoDeckThemeEngine.resolvePalette(candidateThemeId, customColors)
    }
    val suggestedIconLabel = remember(candidateThemeId) {
        AutoDeckThemeEngine.suggestedIconPackLabel(candidateThemeId)
    }
    var applySuggestedIcons by remember(candidateThemeId, defaultApplySuggestedIcons) {
        mutableStateOf(defaultApplySuggestedIcons)
    }
    val playUiClick = LocalUiSoundFeedback.current

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = activePalette.panelMid,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, activePalette.borderSubtle),
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .testTag("theme_preview_dialog")
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = candidateThemeId.displayName,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = activePalette.textPrimary
                        )
                        Text(
                            text = candidateThemeId.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = activePalette.textSecondary
                        )
                    }
                    if (isCurrentlyApplied) {
                        Surface(
                            color = activePalette.accentContainer,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.theme_badge_active),
                                style = MaterialTheme.typography.labelMedium,
                                color = activePalette.textPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                LiveThemeMiniPreview(
                    palette = candidatePalette,
                    showNotificationPreview = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                )

                // Matching Icon Pack Suggestion Row
                Surface(
                    color = activePalette.panelElevated.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, activePalette.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.gridApps(),
                                contentDescription = null,
                                tint = candidatePalette.accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (applySuggestedIcons) {
                                    stringResource(R.string.theme_preview_suggested_icons, suggestedIconLabel)
                                } else {
                                    stringResource(R.string.theme_preview_keep_current_icons, currentIconStyle.displayName)
                                },
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = activePalette.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = applySuggestedIcons,
                            onCheckedChange = {
                                playUiClick()
                                applySuggestedIcons = it
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = candidatePalette.onAccent,
                                checkedTrackColor = candidatePalette.accent,
                                uncheckedThumbColor = activePalette.textSecondary,
                                uncheckedTrackColor = activePalette.panelMid
                            ),
                            modifier = Modifier.testTag("theme_preview_apply_icons_switch")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            playUiClick()
                            onCancel()
                        },
                        border = BorderStroke(1.dp, activePalette.borderSubtle),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = activePalette.textPrimary),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("theme_preview_cancel_button")
                    ) {
                        Text(stringResource(R.string.theme_action_cancel))
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Button(
                        onClick = {
                            playUiClick()
                            onApply(applySuggestedIcons)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = candidatePalette.accent,
                            contentColor = candidatePalette.onAccent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("theme_preview_apply_button")
                    ) {
                        Icon(AutoDeckKiaNavGlyphs.check(), contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.theme_action_apply))
                    }
                }
            }
        }
    }
}
