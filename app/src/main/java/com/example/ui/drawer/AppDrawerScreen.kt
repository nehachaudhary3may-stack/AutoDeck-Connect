package com.example.ui.drawer

import android.graphics.drawable.Drawable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.launcher.AppLauncherRepository
import com.example.launcher.InstalledApp
import com.example.system.LocalUiSoundFeedback
import com.example.system.SystemStatusState
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.icons.StyledAppIcon
import com.example.ui.theme.LocalAutoDeckIconPackConfig
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground

/**
 * AutoDeck 2.0 dedicated App Drawer screen opened from the Home hamburger menu:
 * - Top bar with Back button, live Search bar, and current system clock
 * - Section A: Scrollable touch-friendly grid of all installed launchable Android apps
 * - Section B: Dedicated "Android Settings" option launching system Android Settings
 * - Section C: Dedicated "AutoDeck Settings" option below Android Settings
 */
@Composable
fun AppDrawerScreen(
    systemStatus: SystemStatusState,
    installedApps: List<InstalledApp>,
    isLoadingApps: Boolean,
    onBackToHome: () -> Unit,
    onAppClick: (InstalledApp) -> Unit,
    onAndroidSettingsClick: () -> Unit,
    onAutoDeckSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val filteredApps = remember(installedApps, searchQuery) {
        AppLauncherRepository.filterInstalledApps(installedApps, searchQuery)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .testTag("app_drawer_screen")
    ) {
        ThemeDecorativeBackground(palette = palette, intensity = 0.85f)
        val isWideScreen = maxWidth >= 700.dp
        val isCompactHeight = maxHeight < 460.dp
        val horizontalPad = if (isWideScreen) 24.dp else 16.dp
        val columnCount = when {
            maxWidth >= 1020.dp -> 6
            maxWidth >= 760.dp -> 5
            maxWidth >= 520.dp -> 4
            else -> 3
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Automotive App Drawer Header + Search Bar
            AppDrawerHeader(
                systemStatus = systemStatus,
                searchQuery = searchQuery,
                onSearchQueryChange = { searchQuery = it },
                onBackToHome = onBackToHome,
                isWideScreen = isWideScreen,
                isCompactHeight = isCompactHeight,
                horizontalPad = horizontalPad
            )

            OemHorizontalAccentDivider()

            // Unified scrollable drawer containing Sections A, B, and C
            LazyVerticalGrid(
                columns = GridCells.Fixed(columnCount),
                contentPadding = PaddingValues(
                    start = horizontalPad,
                    end = horizontalPad,
                    top = if (isCompactHeight) 14.dp else 18.dp,
                    bottom = 24.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(if (isWideScreen) 14.dp else 10.dp),
                verticalArrangement = Arrangement.spacedBy(if (isWideScreen) 14.dp else 12.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .testTag("drawer_apps_grid")
            ) {
                // SECTION A HEADER — ALL INSTALLED APPLICATIONS
                item(
                    key = "section_a_header",
                    span = { GridItemSpan(maxLineSpan) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 2.dp)
                            .testTag("drawer_section_apps_header"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.drawer_section_apps),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.2.sp
                            ),
                            color = palette.textPrimary
                        )
                        if (!isLoadingApps) {
                            val countText = if (searchQuery.isBlank()) {
                                stringResource(R.string.drawer_app_count, installedApps.size)
                            } else {
                                stringResource(
                                    R.string.drawer_app_count_filtered,
                                    filteredApps.size,
                                    installedApps.size
                                )
                            }
                            Text(
                                text = countText,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                color = palette.textSecondary,
                                modifier = Modifier.testTag("drawer_app_count_text")
                            )
                        }
                    }
                }

                // SECTION A CONTENT — INSTALLED APPS GRID
                if (isLoadingApps && installedApps.isEmpty()) {
                    item(
                        key = "section_a_loading",
                        span = { GridItemSpan(maxLineSpan) }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = palette.accent,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                } else if (filteredApps.isEmpty()) {
                    item(
                        key = "section_a_empty",
                        span = { GridItemSpan(maxLineSpan) }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(palette.panelMid.copy(alpha = 0.72f))
                                .border(1.dp, palette.borderSubtle, RoundedCornerShape(16.dp))
                                .padding(vertical = 28.dp, horizontal = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(
                                    if (searchQuery.isNotBlank()) {
                                        R.string.drawer_no_apps
                                    } else {
                                        R.string.drawer_no_launchable_apps
                                    }
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textSecondary,
                                textAlign = TextAlign.Center
                            )
                            if (searchQuery.isNotBlank()) {
                                TextButton(onClick = { searchQuery = "" }) {
                                    Text(
                                        text = stringResource(R.string.drawer_clear_search),
                                        color = palette.accent
                                    )
                                }
                            }
                        }
                    }
                } else {
                    items(
                        items = filteredApps,
                        key = { it.uniqueKey }
                    ) { app ->
                        AppDrawerTile(
                            app = app,
                            onClick = { onAppClick(app) }
                        )
                    }
                }

                // Visual separator between Applications Grid and Bottom Settings Sections
                item(
                    key = "settings_sections_divider",
                    span = { GridItemSpan(maxLineSpan) }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp, bottom = 2.dp)
                    ) {
                        OemHorizontalAccentDivider()
                    }
                }

                // SECTION B — ANDROID SETTINGS (separate option at bottom of App Drawer)
                item(
                    key = "section_b_android_settings",
                    span = { GridItemSpan(maxLineSpan) }
                ) {
                    AppDrawerSettingsRow(
                        title = stringResource(R.string.drawer_android_settings_title),
                        subtitle = stringResource(R.string.drawer_android_settings_desc),
                        icon = Icons.Rounded.Settings,
                        testTag = "drawer_android_settings_button",
                        onClick = onAndroidSettingsClick
                    )
                }

                // SECTION C — AUTODECK SETTINGS (separate option directly below Android Settings)
                item(
                    key = "section_c_autodeck_settings",
                    span = { GridItemSpan(maxLineSpan) }
                ) {
                    AppDrawerSettingsRow(
                        title = stringResource(R.string.drawer_autodeck_settings_title),
                        subtitle = stringResource(R.string.drawer_autodeck_settings_desc),
                        icon = Icons.Rounded.Tune,
                        testTag = "drawer_autodeck_settings_button",
                        onClick = onAutoDeckSettingsClick
                    )
                }
            }
        }
    }
}

@Composable
private fun AppDrawerHeader(
    systemStatus: SystemStatusState,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onBackToHome: () -> Unit,
    isWideScreen: Boolean,
    isCompactHeight: Boolean,
    horizontalPad: androidx.compose.ui.unit.Dp
) {
    val palette = LocalAutoDeckTheme.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
            .padding(
                horizontal = horizontalPad,
                vertical = if (isCompactHeight) 8.dp else 12.dp
            ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val playUiClick = LocalUiSoundFeedback.current
            val backInteraction = remember { MutableInteractionSource() }
            val backPressed by backInteraction.collectIsPressedAsState()
            val backScale by animateFloatAsState(
                targetValue = if (backPressed) 0.90f else 1f,
                animationSpec = spring(stiffness = Spring.StiffnessMedium),
                label = "drawer_back_scale"
            )
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .minimumInteractiveComponentSize()
                    .graphicsLayer {
                        scaleX = backScale
                        scaleY = backScale
                    }
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.buttonSurface)
                    .border(BorderStroke(1.dp, palette.borderSubtle), RoundedCornerShape(14.dp))
                    .clickable(
                        interactionSource = backInteraction,
                        indication = ripple(color = palette.accent.copy(alpha = 0.25f)),
                        onClick = {
                            playUiClick()
                            onBackToHome()
                        }
                    )
                    .testTag("drawer_back_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = palette.onButtonSurface,
                    modifier = Modifier.size(24.dp)
                )
            }

            Text(
                text = stringResource(R.string.drawer_title),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = if (isCompactHeight) 20.sp else 23.sp
                ),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            if (isWideScreen) {
                AppDrawerSearchField(
                    query = searchQuery,
                    onQueryChange = onSearchQueryChange,
                    modifier = Modifier.width(340.dp)
                )
            }

            Text(
                text = systemStatus.formattedTime.ifBlank { "--:--" },
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = if (isCompactHeight) 17.sp else 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = palette.textPrimary,
                maxLines = 1,
                modifier = Modifier.testTag("drawer_clock_text")
            )
        }

        if (!isWideScreen) {
            AppDrawerSearchField(
                query = searchQuery,
                onQueryChange = onSearchQueryChange,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun AppDrawerSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = {
            Text(
                text = stringResource(R.string.drawer_search_hint),
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(22.dp)
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("drawer_clear_search_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_clear_search),
                        tint = palette.iconPrimary.copy(alpha = 0.85f)
                    )
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = palette.accent,
            unfocusedBorderColor = palette.borderSubtle,
            focusedContainerColor = palette.panelMid,
            unfocusedContainerColor = palette.panelMid,
            focusedTextColor = palette.textPrimary,
            unfocusedTextColor = palette.textPrimary,
            cursorColor = palette.accent
        ),
        modifier = modifier.testTag("drawer_search_input")
    )
}

@Composable
private fun AppDrawerTile(
    app: InstalledApp,
    onClick: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val iconPackConfig = LocalAutoDeckIconPackConfig.current
    val iconSizeDp = iconPackConfig.sizePreset.drawerIconDp.dp
    val tileMinHeightDp = (iconPackConfig.sizePreset.drawerIconDp + 60).dp
    val playUiClick = LocalUiSoundFeedback.current
    val shape = RoundedCornerShape(16.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "drawer_tile_scale"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = tileMinHeightDp)
            .minimumInteractiveComponentSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(Brush.verticalGradient(listOf(palette.panelTop, palette.panelBottom)))
            .border(BorderStroke(1.dp, palette.borderSubtle), shape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = palette.accent.copy(alpha = 0.24f)),
                onClick = {
                    playUiClick()
                    onClick()
                }
            )
            .padding(horizontal = 10.dp, vertical = 14.dp)
            .testTag("drawer_app_${app.packageName}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AppDrawableIcon(
            drawable = app.icon,
            contentDescription = app.label,
            cacheKey = app.uniqueKey,
            modifier = Modifier.size(iconSizeDp)
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = app.label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.Medium,
                lineHeight = 18.sp
            ),
            color = palette.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun AppDrawerSettingsRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val shape = RoundedCornerShape(16.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.985f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "drawer_settings_row_scale"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 70.dp)
            .minimumInteractiveComponentSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(Brush.verticalGradient(listOf(palette.panelTop, palette.panelBottom)))
            .border(BorderStroke(1.dp, palette.borderSubtle), shape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = palette.accent.copy(alpha = 0.22f)),
                onClick = {
                    playUiClick()
                    onClick()
                }
            )
            .padding(horizontal = 18.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(palette.panelElevated)
                .border(BorderStroke(1.dp, palette.borderSubtle), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.iconPrimary,
                modifier = Modifier.size(24.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 17.sp
                ),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = palette.textSecondary,
            modifier = Modifier.size(26.dp)
        )
    }
}

@Composable
fun AppDrawableIcon(
    drawable: Drawable?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    cacheKey: String? = null
) {
    StyledAppIcon(
        drawable = drawable,
        contentDescription = contentDescription,
        cacheKey = cacheKey,
        modifier = modifier
    )
}
