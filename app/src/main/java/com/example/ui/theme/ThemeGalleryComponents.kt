package com.example.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs

@Composable
fun ThemeGalleryTileCard(
    item: ThemeGalleryItem,
    customColors: CustomThemeColors,
    isActive: Boolean,
    isSelectedForPreview: Boolean,
    isSavedDayTheme: Boolean,
    isSavedNightTheme: Boolean,
    isInSeason: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeUiPalette = LocalAutoDeckTheme.current
    val previewPalette = remember(item.themeId, customColors) {
        AutoDeckThemeEngine.resolvePalette(item.themeId, customColors)
    }

    val borderColor = when {
        isSelectedForPreview -> activeUiPalette.accent
        isActive -> activeUiPalette.accent.copy(alpha = 0.72f)
        else -> activeUiPalette.borderSubtle
    }
    val borderWidth = if (isSelectedForPreview || isActive) 2.dp else 1.dp

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = activeUiPalette.panelTop,
        border = BorderStroke(borderWidth, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag("theme_gallery_card_${item.themeId.key}")
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            // Miniature live cockpit preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(previewPalette.backgroundTop, previewPalette.backgroundBottom)
                        )
                    )
                    .border(1.dp, previewPalette.borderSubtle, RoundedCornerShape(12.dp))
            ) {
                ThemeDecorativeBackground(
                    palette = previewPalette,
                    intensity = 0.65f,
                    showWallpaper = false
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Mini top bar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .width(34.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(previewPalette.textPrimary.copy(alpha = 0.85f))
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (isInSeason) {
                                ThemeMiniPill(
                                    label = stringResource(R.string.theme_gallery_badge_in_season),
                                    bg = previewPalette.accent,
                                    fg = previewPalette.onAccent
                                )
                            } else if (item.isFeaturedObsidian) {
                                ThemeMiniPill(
                                    label = stringResource(R.string.theme_gallery_badge_oem),
                                    bg = previewPalette.accent,
                                    fg = previewPalette.onAccent
                                )
                            }
                        }
                    }

                    // Mini two-card cockpit row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1.2f)
                                .height(30.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(previewPalette.panelMid)
                                .border(0.75.dp, previewPalette.borderSubtle, RoundedCornerShape(6.dp))
                                .padding(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(previewPalette.accent)
                                    .align(Alignment.CenterStart)
                            )
                            Box(
                                modifier = Modifier
                                    .height(4.dp)
                                    .width(24.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(previewPalette.textSecondary.copy(alpha = 0.7f))
                                    .align(Alignment.CenterEnd)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(0.8f)
                                .height(30.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(previewPalette.accentContainer)
                                .border(0.75.dp, previewPalette.accent.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                        )
                    }

                    // Mini bottom dock
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(12.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(previewPalette.bottomBarSurface)
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(4) { idx ->
                            Box(
                                modifier = Modifier
                                    .size(if (idx == 0) 6.dp else 4.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (idx == 0) previewPalette.accent
                                        else previewPalette.iconSubtle.copy(alpha = 0.65f)
                                    )
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = item.themeId.displayName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = activeUiPalette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (isActive) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.checkCircle(filled = true),
                        contentDescription = stringResource(R.string.theme_gallery_active),
                        tint = activeUiPalette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = item.themeId.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = activeUiPalette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ThemeMetaTag(
                    label = if (previewPalette.isLightTheme) {
                        stringResource(R.string.theme_gallery_day)
                    } else {
                        stringResource(R.string.theme_gallery_night)
                    },
                    accentTint = previewPalette.isLightTheme
                )
                if (isSavedDayTheme) {
                    ThemeMetaTag(label = stringResource(R.string.theme_gallery_saved_day), accentTint = true)
                }
                if (isSavedNightTheme) {
                    ThemeMetaTag(label = stringResource(R.string.theme_gallery_saved_night), accentTint = true)
                }
                if (item.seasonLabel.isNotBlank() && !isSavedDayTheme && !isSavedNightTheme) {
                    ThemeMetaTag(label = item.seasonLabel, accentTint = false)
                }
            }
        }
    }
}

@Composable
fun ThemeGalleryInspectorPane(
    item: ThemeGalleryItem,
    customColors: CustomThemeColors,
    isActiveTheme: Boolean,
    isSavedDayTheme: Boolean,
    isSavedNightTheme: Boolean,
    autoCoordinateIcons: Boolean,
    onApplyTheme: (AutoDeckThemeId) -> Unit,
    onSetAsPreferredDayNight: (AutoDeckThemeId, Boolean) -> Unit,
    onEditCustomColors: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeUiPalette = LocalAutoDeckTheme.current
    val previewPalette = remember(item.themeId, customColors) {
        AutoDeckThemeEngine.resolvePalette(item.themeId, customColors)
    }
    val contrastLabel = remember(previewPalette) {
        AutoDeckThemeGalleryCatalog.contrastRatioLabel(previewPalette)
    }
    val wcagOk = remember(previewPalette) {
        AutoDeckThemeGalleryCatalog.isWcagReadable(previewPalette)
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = activeUiPalette.panelTop,
        border = BorderStroke(1.dp, activeUiPalette.borderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .testTag("theme_gallery_inspector")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.themeId.displayName,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = activeUiPalette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("theme_gallery_inspector_title")
                    )
                    Text(
                        text = item.themeId.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = activeUiPalette.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                ThemeMetaTag(
                    label = if (previewPalette.isLightTheme) {
                        stringResource(R.string.theme_gallery_day_variant)
                    } else {
                        stringResource(R.string.theme_gallery_night_variant)
                    },
                    accentTint = true
                )
            }

            // Full mini cockpit preview rendered using the preview theme itself
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(previewPalette.backgroundTop, previewPalette.backgroundBottom)
                        )
                    )
                    .border(1.dp, previewPalette.borderSubtle, RoundedCornerShape(14.dp))
                    .testTag("theme_gallery_live_preview")
            ) {
                ThemeDecorativeBackground(
                    palette = previewPalette,
                    intensity = 0.8f,
                    showWallpaper = false
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Status bar mock
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "09:42",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = previewPalette.textPrimary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                imageVector = AutoDeckKiaVehicleMediaGlyphs.car(filled = true),
                                contentDescription = null,
                                tint = previewPalette.iconPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.settings(filled = true),
                                contentDescription = null,
                                tint = previewPalette.iconSubtle,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }

                    // Cards row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = previewPalette.panelMid,
                            border = BorderStroke(1.dp, previewPalette.borderSubtle),
                            modifier = Modifier.weight(1.15f)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Now Playing",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = previewPalette.textSecondary
                                )
                                Text(
                                    text = "Highway Drive",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = previewPalette.textPrimary,
                                    maxLines = 1
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(previewPalette.sliderTrackBg)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.62f)
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(previewPalette.accent)
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = previewPalette.notificationCardBg,
                            border = BorderStroke(1.dp, previewPalette.accent.copy(alpha = 0.35f)),
                            modifier = Modifier.weight(0.85f)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Creta Cockpit",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = previewPalette.notificationTextSecondary,
                                    maxLines = 1
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = previewPalette.accent
                                ) {
                                    Text(
                                        text = "Active",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = previewPalette.onAccent,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Bottom bar mock
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = previewPalette.bottomBarSurface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Home",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = previewPalette.accent
                            )
                            Text(
                                text = "Media",
                                style = MaterialTheme.typography.labelSmall,
                                color = previewPalette.textSecondary
                            )
                            Text(
                                text = "Maps",
                                style = MaterialTheme.typography.labelSmall,
                                color = previewPalette.textSecondary
                            )
                            Text(
                                text = "Menu",
                                style = MaterialTheme.typography.labelSmall,
                                color = previewPalette.textSecondary
                            )
                        }
                    }
                }
            }

            // Palette swatches
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PaletteSwatchPill("BG", previewPalette.backgroundTop)
                PaletteSwatchPill("Card", previewPalette.panelMid)
                PaletteSwatchPill("Accent", previewPalette.accent)
                PaletteSwatchPill("Text", previewPalette.textPrimary)
                PaletteSwatchPill("Icon", previewPalette.iconPrimary)
            }

            HorizontalDivider(color = activeUiPalette.borderSubtle.copy(alpha = 0.65f))

            // Specs: icon pack + WCAG readability
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (autoCoordinateIcons) {
                            stringResource(R.string.theme_gallery_icon_pack_auto, item.suggestedIconPack)
                        } else {
                            stringResource(R.string.theme_gallery_icon_pack_manual, item.suggestedIconPack)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = activeUiPalette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (wcagOk) {
                            stringResource(R.string.theme_gallery_contrast_pass, contrastLabel)
                        } else {
                            stringResource(R.string.theme_gallery_contrast_note, contrastLabel)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (wcagOk) activeUiPalette.statusGreen else activeUiPalette.warningAmber
                    )
                }
            }

            // Action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onApplyTheme(item.themeId) },
                    enabled = !isActiveTheme,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = activeUiPalette.accent,
                        contentColor = activeUiPalette.onAccent
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1.2f)
                        .minimumInteractiveComponentSize()
                        .testTag("theme_gallery_apply_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.check(),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isActiveTheme) {
                            stringResource(R.string.theme_gallery_applied)
                        } else {
                            stringResource(R.string.theme_gallery_apply)
                        },
                        maxLines = 1
                    )
                }

                val isLight = previewPalette.isLightTheme
                val alreadySavedForMode = if (isLight) isSavedDayTheme else isSavedNightTheme
                OutlinedButton(
                    onClick = { onSetAsPreferredDayNight(item.themeId, isLight) },
                    enabled = !alreadySavedForMode,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, activeUiPalette.accent.copy(alpha = 0.55f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = activeUiPalette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("theme_gallery_set_day_night_button")
                ) {
                    Text(
                        text = when {
                            isLight && isSavedDayTheme -> stringResource(R.string.theme_gallery_saved_day)
                            isLight -> stringResource(R.string.theme_gallery_set_day)
                            isSavedNightTheme -> stringResource(R.string.theme_gallery_saved_night)
                            else -> stringResource(R.string.theme_gallery_set_night)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (item.themeId == AutoDeckThemeId.CUSTOM) {
                OutlinedButton(
                    onClick = onEditCustomColors,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, activeUiPalette.borderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = activeUiPalette.textPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("theme_gallery_edit_custom_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.edit(),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.theme_edit_custom_button))
                }
            }
        }
    }
}

@Composable
private fun ThemeMiniPill(
    label: String,
    bg: Color,
    fg: Color
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = bg
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            ),
            color = fg,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
        )
    }
}

@Composable
private fun ThemeMetaTag(
    label: String,
    accentTint: Boolean
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (accentTint) palette.accentContainer.copy(alpha = 0.65f) else palette.panelElevated,
        border = BorderStroke(
            width = 0.75.dp,
            color = if (accentTint) palette.accent.copy(alpha = 0.45f) else palette.borderSubtle
        )
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = if (accentTint) palette.accentSoft else palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun PaletteSwatchPill(label: String, color: Color) {
    val palette = LocalAutoDeckTheme.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(color)
                .border(1.dp, palette.borderSubtle, CircleShape)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary
        )
    }
}
