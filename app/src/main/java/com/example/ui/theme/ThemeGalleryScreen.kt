package com.example.ui.theme

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.LauncherPreferences
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.settings.CustomThemeEditorDialog

@Composable
fun ThemeGalleryScreen(
    preferences: LauncherPreferences,
    onApplyTheme: (AutoDeckThemeId, Boolean) -> Unit,
    onApplyCustomTheme: (CustomThemeColors) -> Unit,
    onToggleAutoCoordinateIcons: (Boolean) -> Unit,
    onSetPreferredDayNightTheme: (AutoDeckThemeId, Boolean) -> Unit,
    onToggleDayNightNow: () -> Unit,
    onOpenAmbientStudio: () -> Unit,
    onBack: () -> Unit,
    currentMonthOneBased: Int = AutoDeckThemeGalleryCatalog.currentMonthOneBased(),
    headlightFlagState: VehicleNightFlagState = VehicleNightFlagState(null, "Not checked"),
    onUpdateAutoDayNightConfig: ((AutoDayNightConfig) -> Unit)? = null,
    onRefreshAutoDayNightLocation: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    var selectedCategory by rememberSaveable { mutableStateOf(ThemeGalleryCategory.ALL) }
    var inspectedThemeId by rememberSaveable(preferences.themeId) {
        mutableStateOf(preferences.themeId)
    }
    var showCustomEditor by remember { mutableStateOf(false) }
    var showAutoDayNightDialog by remember { mutableStateOf(false) }
    val autoConfig = preferences.ambientThemeStudioConfig.autoDayNightConfig

    val filteredItems = remember(selectedCategory, preferences.customThemeColors) {
        AutoDeckThemeGalleryCatalog.filter(selectedCategory, preferences.customThemeColors)
    }
    val inspectedItem = remember(inspectedThemeId, preferences.customThemeColors) {
        AutoDeckThemeGalleryCatalog.filter(ThemeGalleryCategory.ALL, preferences.customThemeColors)
            .firstOrNull { it.themeId == inspectedThemeId }
            ?: AutoDeckThemeGalleryCatalog.allItems.first()
    }
    val seasonalSuggestion = remember(currentMonthOneBased) {
        AutoDeckThemeGalleryCatalog.activeSeasonalSuggestion(currentMonthOneBased)
    }

    val savedDayTheme = preferences.ambientThemeStudioConfig.dayThemeId
    val savedNightTheme = preferences.ambientThemeStudioConfig.nightThemeId

    BackHandler(onBack = onBack)

    val topInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout)
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .windowInsetsPadding(topInsets)
            .navigationBarsPadding()
            .testTag("theme_gallery_screen")
    ) {
        // Header Bar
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
                modifier = Modifier.testTag("theme_gallery_back_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                    contentDescription = stringResource(R.string.cd_back),
                    tint = palette.textPrimary
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.theme_gallery_title),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(
                        R.string.theme_gallery_active_subtitle,
                        preferences.themeId.displayName,
                        if (palette.isLightTheme) stringResource(R.string.theme_gallery_day)
                        else stringResource(R.string.theme_gallery_night)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onToggleDayNightNow()
                },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("theme_gallery_day_night_toggle")
            ) {
                Icon(
                    imageVector = if (palette.isLightTheme) {
                        AutoDeckKiaVehicleMediaGlyphs.moon()
                    } else {
                        AutoDeckKiaVehicleMediaGlyphs.sun(filled = true)
                    },
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (palette.isLightTheme) {
                        stringResource(R.string.theme_gallery_switch_night)
                    } else {
                        stringResource(R.string.theme_gallery_switch_day)
                    },
                    maxLines = 1
                )
            }

            if (onUpdateAutoDayNightConfig != null) {
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        showAutoDayNightDialog = true
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (autoConfig.mode != AutoDayNightMode.OFF) palette.accent else palette.borderSubtle
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (autoConfig.mode != AutoDayNightMode.OFF) palette.accentContainer else androidx.compose.ui.graphics.Color.Transparent,
                        contentColor = palette.textPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("theme_gallery_auto_day_night_button")
                ) {
                    Text(
                        text = "Auto: ${autoConfig.mode.shortLabel}",
                        maxLines = 1
                    )
                }
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenAmbientStudio()
                },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("theme_gallery_ambient_studio_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.sparkles(),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.ambient_studio_short),
                    maxLines = 1
                )
            }
        }

        // Seasonal suggestion banner (only when current month matches a real seasonal theme)
        if (seasonalSuggestion != null && preferences.themeId != seasonalSuggestion.themeId) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = palette.accentContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 8.dp)
                    .testTag("theme_gallery_seasonal_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.sparkles(),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(
                            R.string.theme_gallery_seasonal_banner_text,
                            seasonalSuggestion.themeId.displayName,
                            seasonalSuggestion.seasonLabel
                        ),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            playUiClick()
                            inspectedThemeId = seasonalSuggestion.themeId
                            selectedCategory = ThemeGalleryCategory.SEASONAL
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("theme_gallery_preview_seasonal_button")
                    ) {
                        Text(
                            text = stringResource(R.string.theme_gallery_preview_cta),
                            color = palette.textPrimary
                        )
                    }
                }
            }
        }

        // Category Filter Row + Auto-coordinate icons switch
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(ThemeGalleryCategory.entries) { category ->
                    val selected = selectedCategory == category
                    val count = AutoDeckThemeGalleryCatalog.countFor(category, preferences.customThemeColors)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) palette.accentContainer else palette.panelElevated,
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) palette.accent else palette.borderSubtle
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable {
                                playUiClick()
                                selectedCategory = category
                            }
                            .testTag("theme_gallery_filter_${category.key}")
                    ) {
                        Text(
                            text = "${category.label} ($count)",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (selected) palette.textPrimary else palette.textSecondary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = stringResource(R.string.theme_gallery_auto_icons_short),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary,
                    maxLines = 1
                )
                Switch(
                    checked = preferences.autoCoordinateIcons,
                    onCheckedChange = { enabled ->
                        playUiClick()
                        onToggleAutoCoordinateIcons(enabled)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = palette.onAccent,
                        checkedTrackColor = palette.accent,
                        uncheckedThumbColor = palette.textSecondary,
                        uncheckedTrackColor = palette.panelElevated
                    ),
                    modifier = Modifier.testTag("theme_gallery_auto_icons_switch")
                )
            }
        }

        HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.65f))

        // Main adaptive content
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val isWide = maxWidth >= 780.dp

            if (isWide) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 196.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        modifier = Modifier
                            .weight(0.58f)
                            .fillMaxHeight()
                            .testTag("theme_gallery_grid")
                    ) {
                        items(filteredItems, key = { it.themeId.key }) { item ->
                            ThemeGalleryTileCard(
                                item = item,
                                customColors = preferences.customThemeColors,
                                isActive = preferences.themeId == item.themeId,
                                isSelectedForPreview = inspectedItem.themeId == item.themeId,
                                isSavedDayTheme = savedDayTheme == item.themeId,
                                isSavedNightTheme = savedNightTheme == item.themeId,
                                isInSeason = item.isInSeason(currentMonthOneBased),
                                onClick = {
                                    playUiClick()
                                    inspectedThemeId = item.themeId
                                }
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(0.42f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                    ) {
                        ThemeGalleryInspectorPane(
                            item = inspectedItem,
                            customColors = preferences.customThemeColors,
                            isActiveTheme = preferences.themeId == inspectedItem.themeId,
                            isSavedDayTheme = savedDayTheme == inspectedItem.themeId,
                            isSavedNightTheme = savedNightTheme == inspectedItem.themeId,
                            autoCoordinateIcons = preferences.autoCoordinateIcons,
                            onApplyTheme = { id ->
                                playUiClick()
                                onApplyTheme(id, preferences.autoCoordinateIcons)
                            },
                            onSetAsPreferredDayNight = { id, isDay ->
                                playUiClick()
                                onSetPreferredDayNightTheme(id, isDay)
                            },
                            onEditCustomColors = {
                                playUiClick()
                                showCustomEditor = true
                            }
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ThemeGalleryInspectorPane(
                        item = inspectedItem,
                        customColors = preferences.customThemeColors,
                        isActiveTheme = preferences.themeId == inspectedItem.themeId,
                        isSavedDayTheme = savedDayTheme == inspectedItem.themeId,
                        isSavedNightTheme = savedNightTheme == inspectedItem.themeId,
                        autoCoordinateIcons = preferences.autoCoordinateIcons,
                        onApplyTheme = { id ->
                            playUiClick()
                            onApplyTheme(id, preferences.autoCoordinateIcons)
                        },
                        onSetAsPreferredDayNight = { id, isDay ->
                            playUiClick()
                            onSetPreferredDayNightTheme(id, isDay)
                        },
                        onEditCustomColors = {
                            playUiClick()
                            showCustomEditor = true
                        }
                    )

                    filteredItems.forEach { item ->
                        ThemeGalleryTileCard(
                            item = item,
                            customColors = preferences.customThemeColors,
                            isActive = preferences.themeId == item.themeId,
                            isSelectedForPreview = inspectedItem.themeId == item.themeId,
                            isSavedDayTheme = savedDayTheme == item.themeId,
                            isSavedNightTheme = savedNightTheme == item.themeId,
                            isInSeason = item.isInSeason(currentMonthOneBased),
                            onClick = {
                                playUiClick()
                                inspectedThemeId = item.themeId
                            }
                        )
                    }
                }
            }
        }
    }

    if (showCustomEditor) {
        CustomThemeEditorDialog(
            initialColors = preferences.customThemeColors,
            onCancel = { showCustomEditor = false },
            onApply = { updated ->
                onApplyCustomTheme(updated)
                inspectedThemeId = AutoDeckThemeId.CUSTOM
                showCustomEditor = false
            }
        )
    }

    if (showAutoDayNightDialog && onUpdateAutoDayNightConfig != null) {
        val resolution = remember(
            autoConfig,
            headlightFlagState.isHeadlightOrNightOn,
            headlightFlagState.ambientLux,
            headlightFlagState.hasLightSensor,
            headlightFlagState.systemBrightnessPercent
        ) {
            AutoDayNightEngine.resolveTarget(
                config = autoConfig,
                nowEpochMs = System.currentTimeMillis(),
                zoneId = java.time.ZoneId.systemDefault(),
                headlightOn = headlightFlagState.isHeadlightOrNightOn,
                ambientLux = headlightFlagState.ambientLux,
                hasLightSensor = headlightFlagState.hasLightSensor,
                systemBrightnessPercent = headlightFlagState.systemBrightnessPercent
            )
        }
        AutoDayNightSettingsDialog(
            config = autoConfig,
            resolution = resolution,
            headlightFlagState = headlightFlagState,
            dayThemeId = savedDayTheme,
            nightThemeId = savedNightTheme,
            onUpdateConfig = onUpdateAutoDayNightConfig,
            onRefreshLocation = { onRefreshAutoDayNightLocation?.invoke() },
            onDismiss = { showAutoDayNightDialog = false }
        )
    }
}
