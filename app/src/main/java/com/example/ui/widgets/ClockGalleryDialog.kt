package com.example.ui.widgets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.UniversalAutoDeckIcon
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.widgets.WidgetWeatherSnapshot

private enum class GalleryFilterTab(val key: String, val label: String) {
    ALL("all", "All (21)"),
    FAVORITES("favorites", "Favorites"),
    ANALOG("analog", "Analog (9)"),
    DIGITAL("digital", "Digital (6)"),
    ADDITIONAL("additional", "Specialty (6)")
}

/**
 * Full-screen landscape-friendly AutoDeck Clock Gallery & Customization modal.
 * Displays live real-time previews of all 21 clock faces (no static images),
 * category filtering, favorites, full color/format customization, and display target toggles.
 */
@Composable
fun ClockGalleryDialog(
    initialConfig: ClockGalleryConfig,
    weatherSnapshot: WidgetWeatherSnapshot = WidgetWeatherSnapshot(),
    onApply: (ClockGalleryConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    var draft by remember(initialConfig) { mutableStateOf(initialConfig.sanitized()) }
    var activeTab by remember { mutableStateOf(GalleryFilterTab.ALL) }

    val filteredFaces = remember(activeTab, draft.favoriteFaceIds) {
        when (activeTab) {
            GalleryFilterTab.ALL -> ClockFaceId.entries.toList()
            GalleryFilterTab.FAVORITES -> ClockFaceId.entries.filter { it in draft.favoriteFaceIds }
            GalleryFilterTab.ANALOG -> ClockFaceId.analogFaces
            GalleryFilterTab.DIGITAL -> ClockFaceId.digitalFaces
            GalleryFilterTab.ADDITIONAL -> ClockFaceId.additionalFaces
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = palette.panelMid,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, palette.borderSubtle),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 1180.dp)
                .fillMaxHeight(0.92f)
                .testTag("clock_gallery_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    UniversalAutoDeckIcon(
                        iconKey = "clock",
                        contentDescription = null,
                        size = 38.dp,
                        isActive = true
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.clock_gallery_title),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${draft.selectedFaceId.title} • ${draft.favoriteFaceIds.size} saved",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                            maxLines = 1
                        )
                    }
                    TextButton(
                        onClick = {
                            playUiClick()
                            draft = ClockGalleryConfig.defaultConfig()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("clock_gallery_restore_default")
                    ) {
                        Icon(AutoDeckKiaNavGlyphs.restore(), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.clock_gallery_restore_default), maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { playUiClick(); onDismiss() },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("clock_gallery_cancel")
                    ) {
                        Text("Cancel", maxLines = 1)
                    }
                    Button(
                        onClick = {
                            playUiClick()
                            onApply(draft.sanitized())
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("clock_gallery_apply")
                    ) {
                        Text("Apply", maxLines = 1)
                    }
                }

                // Category filter tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .testTag("clock_gallery_category_strip"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GalleryFilterTab.entries.forEach { tab ->
                        val selected = activeTab == tab
                        val labelText = if (tab == GalleryFilterTab.FAVORITES) {
                            "Favorites (${draft.favoriteFaceIds.size})"
                        } else {
                            tab.label
                        }
                        Surface(
                            onClick = { playUiClick(); activeTab = tab },
                            shape = RoundedCornerShape(50),
                            color = if (selected) palette.accentContainer else palette.panelElevated,
                            border = BorderStroke(1.dp, if (selected) palette.accent else palette.borderSubtle),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("clock_gallery_tab_${tab.key}")
                        ) {
                            Text(
                                text = labelText,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (selected) palette.accent else palette.textPrimary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                maxLines = 1
                            )
                        }
                    }
                }

                // Split landscape layout: Left = Live 21-face grid | Right = Live preview & customization
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Left: Face Grid
                    if (filteredFaces.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .weight(0.56f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(16.dp))
                                .background(palette.panelBottom)
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaNavGlyphs.star(filled = false),
                                    contentDescription = null,
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(30.dp)
                                )
                                Text(
                                    text = stringResource(R.string.clock_gallery_no_favorites),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = stringResource(R.string.clock_gallery_no_favorites_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 152.dp),
                            modifier = Modifier
                                .weight(0.56f)
                                .fillMaxHeight()
                                .testTag("clock_gallery_grid"),
                            contentPadding = PaddingValues(bottom = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filteredFaces, key = { it.key }) { faceId ->
                                val isSelected = draft.selectedFaceId == faceId
                                val isFav = faceId in draft.favoriteFaceIds
                                val previewConfig = remember(faceId, draft.dialColor, draft.handColor, draft.accentColor, draft.backgroundStyle, draft.use24HourFormat, draft.showSecondHand, isSelected) {
                                    if (isSelected) draft else ClockGalleryConfig().withFaceSelected(faceId).copy(
                                        use24HourFormat = draft.use24HourFormat
                                    )
                                }
                                Surface(
                                    onClick = {
                                        playUiClick()
                                        draft = draft.withFaceSelected(faceId)
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isSelected) palette.accentContainer.copy(alpha = 0.52f) else palette.panelElevated,
                                    border = BorderStroke(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) palette.accent else palette.borderSubtle
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("clock_gallery_face_card_${faceId.key}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(92.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(palette.panelBottom)
                                        ) {
                                            ClockGalleryFace(
                                                config = previewConfig,
                                                weatherSnapshot = weatherSnapshot,
                                                isPreview = true,
                                                enableSmoothSweep = false
                                            )
                                            IconButton(
                                                onClick = {
                                                    playUiClick()
                                                    draft = draft.toggleFavorite(faceId)
                                                },
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("clock_gallery_fav_${faceId.key}")
                                            ) {
                                                Icon(
                                                    imageVector = AutoDeckKiaNavGlyphs.star(filled = isFav),
                                                    contentDescription = if (isFav) "Remove from favorites" else "Save to favorites",
                                                    tint = if (isFav) Color(0xFFFFC14D) else palette.textSecondary.copy(alpha = 0.7f),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = faceId.title,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                                            ),
                                            color = if (isSelected) palette.accent else palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = faceId.category.title,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textSecondary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Right: Hero live preview + Customization Inspector
                    Column(
                        modifier = Modifier
                            .weight(0.44f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(168.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Brush.verticalGradient(listOf(palette.panelTop, palette.panelBottom)))
                                .border(1.dp, palette.accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                                .testTag("clock_gallery_preview")
                        ) {
                            ClockGalleryFace(
                                config = draft,
                                weatherSnapshot = weatherSnapshot,
                                heroLayout = true,
                                enableSmoothSweep = true
                            )
                            val isSelectedFav = draft.selectedFaceId in draft.favoriteFaceIds
                            IconButton(
                                onClick = {
                                    playUiClick()
                                    draft = draft.toggleFavorite(draft.selectedFaceId)
                                },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .minimumInteractiveComponentSize()
                                    .testTag("clock_gallery_preview_fav_button")
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaNavGlyphs.star(filled = isSelectedFav),
                                    contentDescription = if (isSelectedFav) "Remove favorite" else "Favorite this clock",
                                    tint = if (isSelectedFav) Color(0xFFFFC14D) else palette.textSecondary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        Text(
                            text = draft.selectedFaceId.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )

                        // Display Locations (Main Home, Widget Dashboard, Screensaver)
                        GallerySectionHeader("Display Locations")
                        GalleryToggleLine("Main Home Screen", draft.displayTargets.showOnHome, "clock_target_home") {
                            draft = draft.copy(displayTargets = draft.displayTargets.copy(showOnHome = it))
                        }
                        GalleryToggleLine("Widget Dashboard", draft.displayTargets.showOnWidgetDashboard, "clock_target_dashboard") {
                            draft = draft.copy(displayTargets = draft.displayTargets.copy(showOnWidgetDashboard = it))
                        }
                        GalleryToggleLine("Clock Screensaver", draft.displayTargets.useAsScreensaver, "clock_target_screensaver") {
                            draft = draft.copy(displayTargets = draft.displayTargets.copy(useAsScreensaver = it))
                        }

                        // Dial colour
                        GallerySectionHeader("Dial Colour")
                        GallerySwatchRow(
                            items = ClockDialColor.entries,
                            selected = draft.dialColor,
                            label = { it.label },
                            colorOf = { it.toColorOrNull() ?: palette.panelElevated },
                            tagPrefix = "clock_gallery_dial_",
                            keyOf = { it.key },
                            onSelect = { playUiClick(); draft = draft.copy(dialColor = it) }
                        )

                        // Hand colour
                        GallerySectionHeader("Hand Colour")
                        GallerySwatchRow(
                            items = ClockHandColor.entries,
                            selected = draft.handColor,
                            label = { it.label },
                            colorOf = { it.toColorOrNull() ?: palette.textPrimary },
                            tagPrefix = "clock_gallery_hand_",
                            keyOf = { it.key },
                            onSelect = { playUiClick(); draft = draft.copy(handColor = it) }
                        )

                        // Background
                        GallerySectionHeader("Background")
                        GallerySwatchRow(
                            items = ClockBackgroundStyle.entries,
                            selected = draft.backgroundStyle,
                            label = { it.label },
                            colorOf = { it.toColorOrNull() ?: palette.panelBottom },
                            tagPrefix = "clock_gallery_bg_",
                            keyOf = { it.key },
                            onSelect = { playUiClick(); draft = draft.copy(backgroundStyle = it) }
                        )

                        // Accent
                        GallerySectionHeader("Accent Colour")
                        GallerySwatchRow(
                            items = ClockAccentChoice.entries,
                            selected = draft.accentColor,
                            label = { it.label },
                            colorOf = { it.toColorOrNull() ?: palette.accent },
                            tagPrefix = "clock_gallery_accent_",
                            keyOf = { it.key },
                            onSelect = { playUiClick(); draft = draft.copy(accentColor = it) }
                        )

                        // Day / Night Appearance
                        GallerySectionHeader("Appearance")
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ClockAppearanceMode.entries.forEach { mode ->
                                val sel = draft.appearanceMode == mode
                                Surface(
                                    onClick = { playUiClick(); draft = draft.copy(appearanceMode = mode) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (sel) palette.accentContainer else palette.panelElevated,
                                    border = BorderStroke(1.dp, if (sel) palette.accent else palette.borderSubtle),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("clock_gallery_appearance_${mode.key}")
                                ) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (sel) palette.accent else palette.textPrimary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                    )
                                }
                            }
                        }

                        // World / Dual Time Zone picker
                        if (draft.selectedFaceId == ClockFaceId.WORLD_CLOCK || draft.selectedFaceId == ClockFaceId.DUAL_TIME) {
                            GallerySectionHeader("Secondary Time Zone")
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                WORLD_CLOCK_ZONES.forEach { z ->
                                    val sel = draft.secondaryZoneId == z.zoneId
                                    Surface(
                                        onClick = { playUiClick(); draft = draft.copy(secondaryZoneId = z.zoneId) },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (sel) palette.accentContainer else palette.panelElevated,
                                        border = BorderStroke(1.dp, if (sel) palette.accent else palette.borderSubtle),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("clock_gallery_zone_${z.shortLabel.lowercase()}")
                                    ) {
                                        Text(
                                            text = "${z.shortLabel} • ${z.cityName}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (sel) palette.accent else palette.textPrimary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Format & Visibility toggles
                        GallerySectionHeader("Display Options")
                        GalleryToggleLine("Show Date", draft.showDate, "clock_gallery_toggle_date") {
                            draft = draft.copy(showDate = it)
                        }
                        GalleryToggleLine("Show Day", draft.showDay, "clock_gallery_toggle_day") {
                            draft = draft.copy(showDay = it)
                        }
                        GalleryToggleLine("24-Hour Format", draft.use24HourFormat, "clock_gallery_toggle_24h") {
                            draft = draft.copy(use24HourFormat = it)
                        }
                        GalleryToggleLine("Show Second Hand / Seconds", draft.showSecondHand, "clock_gallery_toggle_seconds") {
                            draft = draft.copy(showSecondHand = it)
                        }
                        GalleryToggleLine("Show Dial Numbers", draft.showNumbers, "clock_gallery_toggle_numbers") {
                            draft = draft.copy(showNumbers = it)
                        }

                        Column(modifier = Modifier.padding(bottom = 8.dp)) {
                            Text(
                                text = "Clock Scale: ${draft.clockSizePercent}%",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.textPrimary
                            )
                            Slider(
                                value = draft.clockSizePercent.toFloat(),
                                onValueChange = { draft = draft.copy(clockSizePercent = it.toInt()) },
                                valueRange = 75f..120f,
                                modifier = Modifier.testTag("clock_gallery_size_slider")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GallerySectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        color = LocalAutoDeckTheme.current.textSecondary,
        modifier = Modifier.padding(top = 2.dp)
    )
}

@Composable
private fun <T> GallerySwatchRow(
    items: List<T>,
    selected: T,
    label: (T) -> String,
    colorOf: (T) -> Color,
    tagPrefix: String,
    keyOf: (T) -> String,
    onSelect: (T) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { item ->
            val sel = item == selected
            Surface(
                onClick = { onSelect(item) },
                shape = RoundedCornerShape(10.dp),
                color = if (sel) palette.accentContainer else palette.panelElevated,
                border = BorderStroke(1.dp, if (sel) palette.accent else palette.borderSubtle),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("$tagPrefix${keyOf(item)}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(colorOf(item))
                            .border(1.dp, palette.borderSubtle, CircleShape)
                    )
                    Text(
                        text = label(item),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (sel) palette.accent else palette.textPrimary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun GalleryToggleLine(
    label: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
