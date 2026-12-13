package com.example.ui.settings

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.LauncherPreferences
import com.example.launcher.InstalledApp
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemPanelCard
import com.example.ui.icons.StyledAppIcon
import com.example.ui.icons.StyledPreviewVectorIcon
import com.example.ui.theme.AutoDeckIconStyle
import com.example.ui.theme.AutoDeckPalette
import com.example.ui.theme.AutoDeckThemeEngine
import com.example.ui.theme.IconShapePreset
import com.example.ui.theme.IconSizePreset
import com.example.ui.theme.LocalAutoDeckTheme

private data class FallbackPreviewGlyph(
    val label: String,
    val icon: ImageVector,
    val accent: Color
)

private val FALLBACK_PREVIEW_GLYPHS = listOf(
    FallbackPreviewGlyph("Maps", Icons.Rounded.Map, Color(0xFF42A5F5)),
    FallbackPreviewGlyph("Music", Icons.Rounded.MusicNote, Color(0xFFAB47BC)),
    FallbackPreviewGlyph("Phone", Icons.Rounded.Call, Color(0xFF4CAF50)),
    FallbackPreviewGlyph("Radio", Icons.Rounded.Radio, Color(0xFFFFA726)),
    FallbackPreviewGlyph("Video", Icons.Rounded.Videocam, Color(0xFFEF5350)),
    FallbackPreviewGlyph("Settings", Icons.Rounded.Settings, Color(0xFF78909C))
)

/**
 * Dedicated "Icon Pack" settings section integrated cleanly into AutoDeck Settings.
 *
 * Features:
 * - All 8 offline icon packs with live 2x2 preview cards rendered from real installed apps
 * - Interactive Preview Dialog before applying (live App Drawer preview with Apply / Cancel)
 * - Icon Size customization (Compact / Standard / Large)
 * - Icon Shape customization (Pack Default / Rounded Square / Soft Rounded / Circle)
 * - One-tap Restore Original Icons and theme-matched suggestion banner
 */
@Composable
fun IconPackSettingsSection(
    preferences: LauncherPreferences,
    installedApps: List<InstalledApp>,
    onApplyIconPack: (AutoDeckIconStyle, IconSizePreset, IconShapePreset) -> Unit,
    onSelectIconSize: (IconSizePreset) -> Unit,
    onSelectIconShape: (IconShapePreset) -> Unit,
    onRestoreOriginalIcons: () -> Unit,
    onAutoCoordinateIconsChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    var previewingStyle by remember { mutableStateOf<AutoDeckIconStyle?>(null) }

    val recommendedStyle = remember(preferences.themeId) {
        AutoDeckThemeEngine.recommendedIconStyleForTheme(preferences.themeId)
    }
    val suggestedPackLabel = remember(preferences.themeId) {
        AutoDeckThemeEngine.suggestedIconPackLabel(preferences.themeId)
    }
    val previewApps = remember(installedApps) {
        installedApps.take(6)
    }
    val isAlreadyOriginalDefault = preferences.iconStyle == AutoDeckIconStyle.ORIGINAL &&
        preferences.iconSizePreset == IconSizePreset.STANDARD &&
        preferences.iconShapePreset == IconShapePreset.THEME_DEFAULT

    OemPanelCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_icon_pack_section"),
        cornerRadius = 16.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Section Header + One-Tap Restore Original Icons
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GridView,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.settings_section_icon_pack),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = stringResource(
                                R.string.icon_pack_active_summary,
                                preferences.iconStyle.displayName,
                                preferences.iconSizePreset.displayName
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onRestoreOriginalIcons()
                    },
                    enabled = !isAlreadyOriginalDefault,
                    border = BorderStroke(
                        1.dp,
                        if (isAlreadyOriginalDefault) palette.borderSubtle else palette.accent.copy(alpha = 0.60f)
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = palette.textPrimary,
                        disabledContentColor = palette.textSecondary.copy(alpha = 0.55f)
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("icon_pack_restore_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Restore,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.icon_pack_restore_original),
                        maxLines = 1
                    )
                }
            }

            // Theme-matched suggestion banner when current icon pack differs from active theme recommendation
            if (preferences.iconStyle != recommendedStyle) {
                Surface(
                    color = palette.accentContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("icon_pack_theme_suggestion_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(
                                    R.string.icon_pack_suggested_banner,
                                    preferences.themeId.displayName,
                                    suggestedPackLabel
                                ),
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = palette.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                playUiClick()
                                onApplyIconPack(
                                    recommendedStyle,
                                    preferences.iconSizePreset,
                                    preferences.iconShapePreset
                                )
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.onAccent
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("icon_pack_apply_theme_suggestion_button")
                        ) {
                            Text(
                                text = stringResource(R.string.icon_pack_apply_suggestion),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // 8 Icon Pack Preview Cards (live 2x2 real installed app icon previews)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AutoDeckIconStyle.entries.forEach { style ->
                    IconPackPreviewCard(
                        style = style,
                        shapePreset = preferences.iconShapePreset,
                        palette = palette,
                        previewApps = previewApps,
                        isSelected = preferences.iconStyle == style,
                        isThemeRecommended = recommendedStyle == style,
                        onClick = {
                            playUiClick()
                            previewingStyle = style
                        }
                    )
                }
            }

            Text(
                text = stringResource(R.string.icon_pack_tap_to_preview),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )

            HorizontalDivider(color = palette.borderSubtle)

            // Icon Size Selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.icon_pack_size_label),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconSizePreset.entries.forEach { sizePreset ->
                        val selected = preferences.iconSizePreset == sizePreset
                        FilterChip(
                            selected = selected,
                            onClick = {
                                playUiClick()
                                onSelectIconSize(sizePreset)
                            },
                            label = {
                                Text(
                                    text = sizePreset.displayName,
                                    maxLines = 1
                                )
                            },
                            leadingIcon = if (selected) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else {
                                null
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accent,
                                selectedLabelColor = palette.onAccent,
                                selectedLeadingIconColor = palette.onAccent,
                                containerColor = palette.panelElevated.copy(alpha = 0.65f),
                                labelColor = palette.textPrimary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = palette.borderSubtle,
                                selectedBorderColor = palette.accent
                            ),
                            modifier = Modifier.testTag("icon_size_chip_${sizePreset.key}")
                        )
                    }
                }
            }

            // Icon Shape Selector (disabled gracefully on Original Icons)
            val shapeSupported = preferences.iconPackConfig.supportsCustomShape
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.icon_pack_shape_label),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = if (shapeSupported) palette.textPrimary else palette.textSecondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconShapePreset.entries.forEach { shapePreset ->
                        val selected = preferences.iconShapePreset == shapePreset
                        FilterChip(
                            selected = selected && shapeSupported,
                            enabled = shapeSupported,
                            onClick = {
                                playUiClick()
                                onSelectIconShape(shapePreset)
                            },
                            label = {
                                Text(
                                    text = shapePreset.displayName,
                                    maxLines = 1
                                )
                            },
                            leadingIcon = if (selected && shapeSupported) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else {
                                null
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accent,
                                selectedLabelColor = palette.onAccent,
                                selectedLeadingIconColor = palette.onAccent,
                                containerColor = palette.panelElevated.copy(alpha = 0.65f),
                                labelColor = palette.textPrimary,
                                disabledContainerColor = palette.panelElevated.copy(alpha = 0.30f),
                                disabledLabelColor = palette.textSecondary.copy(alpha = 0.60f)
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = shapeSupported,
                                selected = selected && shapeSupported,
                                borderColor = palette.borderSubtle,
                                selectedBorderColor = palette.accent,
                                disabledBorderColor = palette.borderSubtle.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier.testTag("icon_shape_chip_${shapePreset.key}")
                        )
                    }
                }
                if (!shapeSupported) {
                    Text(
                        text = stringResource(R.string.icon_pack_shape_original_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }

            HorizontalDivider(color = palette.borderSubtle)

            // Auto-Match Icon Pack with Theme toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.icon_style_auto_coordinate_title),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = palette.textPrimary
                    )
                    Text(
                        text = stringResource(R.string.icon_style_auto_coordinate_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(
                    checked = preferences.autoCoordinateIcons,
                    onCheckedChange = {
                        playUiClick()
                        onAutoCoordinateIconsChange(it)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = palette.onAccent,
                        checkedTrackColor = palette.accent,
                        uncheckedThumbColor = palette.textSecondary,
                        uncheckedTrackColor = palette.panelElevated
                    ),
                    modifier = Modifier.testTag("icon_pack_auto_coordinate_switch")
                )
            }
        }
    }

    // Live Icon Pack Preview Dialog before applying
    previewingStyle?.let { candidateStyle ->
        IconPackPreviewDialog(
            candidateStyle = candidateStyle,
            initialSizePreset = preferences.iconSizePreset,
            initialShapePreset = preferences.iconShapePreset,
            isCurrentlyActive = preferences.iconStyle == candidateStyle,
            isThemeRecommended = recommendedStyle == candidateStyle,
            previewApps = previewApps,
            palette = palette,
            onCancel = { previewingStyle = null },
            onApply = { sizePreset, shapePreset ->
                onApplyIconPack(candidateStyle, sizePreset, shapePreset)
                previewingStyle = null
            }
        )
    }
}

@Composable
private fun IconPackPreviewCard(
    style: AutoDeckIconStyle,
    shapePreset: IconShapePreset,
    palette: AutoDeckPalette,
    previewApps: List<InstalledApp>,
    isSelected: Boolean,
    isThemeRecommended: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(152.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(palette.panelElevated.copy(alpha = 0.65f))
            .border(
                BorderStroke(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = if (isSelected) palette.accent else palette.borderSubtle
                ),
                RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(10.dp)
            .testTag("icon_pack_card_${style.key}"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Card top indicator row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (isThemeRecommended) {
                Surface(
                    color = palette.accentContainer,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.icon_pack_badge_suggested),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = palette.textPrimary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            } else {
                Spacer(modifier = Modifier.height(16.dp))
            }
            if (isSelected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = stringResource(R.string.theme_badge_active),
                    tint = palette.accent,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        // 2x2 Mini Real-App Preview Grid
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(11.dp))
                .background(palette.backgroundBottom.copy(alpha = 0.72f))
                .border(0.8.dp, palette.borderSubtle, RoundedCornerShape(11.dp))
                .padding(8.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (rowIdx in 0..1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (colIdx in 0..1) {
                            val idx = rowIdx * 2 + colIdx
                            val app = previewApps.getOrNull(idx)
                            if (app != null) {
                                StyledAppIcon(
                                    drawable = app.icon,
                                    contentDescription = app.label,
                                    iconStyle = style,
                                    shapePreset = shapePreset,
                                    palette = palette,
                                    cacheKey = app.uniqueKey,
                                    modifier = Modifier.size(34.dp)
                                )
                            } else {
                                val fallback = FALLBACK_PREVIEW_GLYPHS[idx % FALLBACK_PREVIEW_GLYPHS.size]
                                StyledPreviewVectorIcon(
                                    icon = fallback.icon,
                                    contentDescription = fallback.label,
                                    accentTint = fallback.accent,
                                    iconStyle = style,
                                    shapePreset = shapePreset,
                                    palette = palette,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = style.displayName,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = style.subtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = palette.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun IconPackPreviewDialog(
    candidateStyle: AutoDeckIconStyle,
    initialSizePreset: IconSizePreset,
    initialShapePreset: IconShapePreset,
    isCurrentlyActive: Boolean,
    isThemeRecommended: Boolean,
    previewApps: List<InstalledApp>,
    palette: AutoDeckPalette,
    onCancel: () -> Unit,
    onApply: (IconSizePreset, IconShapePreset) -> Unit
) {
    val playUiClick = LocalUiSoundFeedback.current
    var draftSize by remember(candidateStyle, initialSizePreset) { mutableStateOf(initialSizePreset) }
    var draftShape by remember(candidateStyle, initialShapePreset) { mutableStateOf(initialShapePreset) }
    val shapeSupported = candidateStyle != AutoDeckIconStyle.ORIGINAL

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = palette.panelMid,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, palette.borderSubtle),
            modifier = Modifier
                .fillMaxWidth(0.78f)
                .testTag("icon_pack_preview_dialog")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = candidateStyle.displayName,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = candidateStyle.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (isThemeRecommended) {
                            Surface(
                                color = palette.accentContainer,
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.icon_pack_badge_suggested),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                        if (isCurrentlyActive) {
                            Surface(
                                color = palette.accent.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f))
                            ) {
                                Text(
                                    text = stringResource(R.string.theme_badge_active),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                // Live App Drawer Preview Panel using Real Installed Apps
                Surface(
                    color = palette.backgroundBottom,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.icon_pack_preview_drawer_title),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textSecondary
                        )

                        val previewCount = 6
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            for (index in 0 until previewCount) {
                                val app = previewApps.getOrNull(index)
                                val iconDp = draftSize.drawerIconDp.dp
                                Column(
                                    modifier = Modifier
                                        .width((draftSize.drawerIconDp + 34).dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(palette.panelTop.copy(alpha = 0.85f))
                                        .border(0.8.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                                        .padding(horizontal = 8.dp, vertical = 10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (app != null) {
                                        StyledAppIcon(
                                            drawable = app.icon,
                                            contentDescription = app.label,
                                            iconStyle = candidateStyle,
                                            shapePreset = draftShape,
                                            palette = palette,
                                            cacheKey = app.uniqueKey,
                                            modifier = Modifier.size(iconDp)
                                        )
                                        Text(
                                            text = app.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center
                                        )
                                    } else {
                                        val fallback = FALLBACK_PREVIEW_GLYPHS[index % FALLBACK_PREVIEW_GLYPHS.size]
                                        StyledPreviewVectorIcon(
                                            icon = fallback.icon,
                                            contentDescription = fallback.label,
                                            accentTint = fallback.accent,
                                            iconStyle = candidateStyle,
                                            shapePreset = draftShape,
                                            palette = palette,
                                            modifier = Modifier.size(iconDp)
                                        )
                                        Text(
                                            text = fallback.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = stringResource(R.string.icon_pack_preview_offline_note),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                }

                // Live Size & Shape Controls Inside Preview Modal
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.icon_pack_size_label),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textSecondary
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            IconSizePreset.entries.forEach { preset ->
                                val selected = draftSize == preset
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        playUiClick()
                                        draftSize = preset
                                    },
                                    label = { Text(preset.displayName, maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = palette.accent,
                                        selectedLabelColor = palette.onAccent,
                                        containerColor = palette.panelElevated,
                                        labelColor = palette.textPrimary
                                    ),
                                    modifier = Modifier.testTag("icon_preview_size_${preset.key}")
                                )
                            }
                        }
                    }

                    if (shapeSupported) {
                        Column(
                            modifier = Modifier.weight(1.3f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.icon_pack_shape_label),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textSecondary
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                IconShapePreset.entries.forEach { preset ->
                                    val selected = draftShape == preset
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            playUiClick()
                                            draftShape = preset
                                        },
                                        label = { Text(preset.displayName, maxLines = 1) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = palette.accent,
                                            selectedLabelColor = palette.onAccent,
                                            containerColor = palette.panelElevated,
                                            labelColor = palette.textPrimary
                                        ),
                                        modifier = Modifier.testTag("icon_preview_shape_${preset.key}")
                                    )
                                }
                            }
                        }
                    }
                }

                // Action Row: Cancel & Apply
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
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("icon_pack_preview_cancel_button")
                    ) {
                        Text(stringResource(R.string.theme_action_cancel))
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Button(
                        onClick = {
                            playUiClick()
                            onApply(draftSize, draftShape)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("icon_pack_preview_apply_button")
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.theme_action_apply))
                    }
                }
            }
        }
    }
}
