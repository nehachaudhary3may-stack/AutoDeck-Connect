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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.example.launcher.PersonalAppShortcut
import com.example.launcher.ShortcutIconKey
import com.example.system.LocalUiSoundFeedback
import com.example.system.SystemStatusState
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.icons.StyledAppIcon
import com.example.ui.theme.LocalAutoDeckIconPackConfig
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground
import kotlinx.coroutines.launch

/**
 * AutoDeck 2.0 dedicated App Drawer screen opened from the Home hamburger menu:
 * - Top bar with Back button, live Search bar, Organize toggle, Drive Mode pill, and clock
 * - Favourites & Recently Opened horizontal strips
 * - Multi-page HorizontalPager All Applications grid with page indicator dots (or filtered grid when searching/organizing)
 * - Dedicated Android Settings & AutoDeck Settings rows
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
    favoriteAppPackages: List<String> = emptyList(),
    recentAppPackages: List<String> = emptyList(),
    hiddenAppPackages: Set<String> = emptySet(),
    onToggleFavorite: (String) -> Unit = {},
    onMoveFavorite: (String, Int) -> Unit = { _, _ -> },
    onToggleHidden: (String) -> Unit = {},
    onOpenDriveMode: () -> Unit = {},
    onOpenSplitScreen: () -> Unit = {},
    personalShortcuts: List<PersonalAppShortcut> = emptyList(),
    appLaunchCounts: Map<String, Int> = emptyMap(),
    onSavePersonalShortcut: (packageName: String, customName: String, iconKey: ShortcutIconKey) -> Unit = { _, _, _ -> },
    onRemovePersonalShortcut: (String) -> Unit = {},
    onMovePersonalShortcut: (String, Int) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val coroutineScope = rememberCoroutineScope()

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var isOrganizeMode by rememberSaveable { mutableStateOf(false) }
    var showHiddenInOrganize by rememberSaveable { mutableStateOf(true) }
    var showShortcutDialog by remember { mutableStateOf(false) }
    var shortcutDialogTargetApp by remember { mutableStateOf<InstalledApp?>(null) }

    val shortcutByPackage = remember(personalShortcuts) {
        personalShortcuts.associateBy { it.packageName }
    }

    val visibleAppsBase = remember(installedApps, hiddenAppPackages, isOrganizeMode, showHiddenInOrganize) {
        if (isOrganizeMode && showHiddenInOrganize) {
            installedApps
        } else {
            installedApps.filterNot { it.packageName in hiddenAppPackages }
        }
    }

    val filteredApps = remember(visibleAppsBase, searchQuery, shortcutByPackage) {
        val q = searchQuery.trim()
        if (q.isBlank()) {
            visibleAppsBase
        } else {
            visibleAppsBase.filter { app ->
                val customLabel = shortcutByPackage[app.packageName]?.customName.orEmpty()
                app.label.contains(q, ignoreCase = true) ||
                    customLabel.contains(q, ignoreCase = true) ||
                    app.packageName.contains(q, ignoreCase = true)
            }
        }
    }

    val appByPackage = remember(installedApps) {
        installedApps.associateBy { it.packageName }
    }
    val orderedFavoritePackages = remember(favoriteAppPackages, personalShortcuts) {
        (favoriteAppPackages + personalShortcuts.map { it.packageName }).distinct()
    }
    val favoriteApps = remember(orderedFavoritePackages, appByPackage, hiddenAppPackages, isOrganizeMode) {
        orderedFavoritePackages.mapNotNull { pkg -> appByPackage[pkg] }
            .filter { isOrganizeMode || it.packageName !in hiddenAppPackages }
    }
    val recentApps = remember(recentAppPackages, appByPackage, hiddenAppPackages) {
        recentAppPackages.mapNotNull { pkg -> appByPackage[pkg] }
            .filter { it.packageName !in hiddenAppPackages }
            .take(6)
    }
    val frequentApps = remember(installedApps, appLaunchCounts, hiddenAppPackages) {
        installedApps
            .filter { it.packageName !in hiddenAppPackages && (appLaunchCounts[it.packageName] ?: 0) > 0 }
            .sortedByDescending { appLaunchCounts[it.packageName] ?: 0 }
            .take(6)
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
        val rowsPerPage = if (isCompactHeight) 2 else 2
        val itemsPerPage = (columnCount * rowsPerPage).coerceAtLeast(6)

        Column(modifier = Modifier.fillMaxSize()) {
            // Automotive App Drawer Header + Search Bar + Organize / Drive Mode pills
            AppDrawerHeader(
                systemStatus = systemStatus,
                searchQuery = searchQuery,
                onSearchQueryChange = { searchQuery = it },
                onBackToHome = onBackToHome,
                isOrganizeMode = isOrganizeMode,
                onToggleOrganizeMode = { isOrganizeMode = !isOrganizeMode },
                onOpenDriveMode = onOpenDriveMode,
                onOpenSplitScreen = onOpenSplitScreen,
                isWideScreen = isWideScreen,
                isCompactHeight = isCompactHeight,
                horizontalPad = horizontalPad
            )

            OemHorizontalAccentDivider()

            val usePagedApps = searchQuery.isBlank() && !isOrganizeMode && filteredApps.isNotEmpty() && !isLoadingApps

            if (usePagedApps) {
                val pages = remember(filteredApps, itemsPerPage) {
                    filteredApps.chunked(itemsPerPage)
                }
                val pagerState = rememberPagerState(pageCount = { pages.size.coerceAtLeast(1) })

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(
                            start = horizontalPad,
                            end = horizontalPad,
                            top = if (isCompactHeight) 10.dp else 14.dp,
                            bottom = 24.dp
                        ),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Favourites / Personal Shortcuts Strip
                    if (favoriteApps.isNotEmpty() || installedApps.isNotEmpty()) {
                        AppDrawerHorizontalStrip(
                            title = stringResource(R.string.drawer_favourites_title),
                            icon = AutoDeckKiaNavGlyphs.star(filled = true),
                            apps = favoriteApps,
                            shortcutByPackage = shortcutByPackage,
                            onAppClick = onAppClick,
                            onAddShortcutClick = if (installedApps.isNotEmpty()) {
                                {
                                    shortcutDialogTargetApp = null
                                    showShortcutDialog = true
                                }
                            } else {
                                null
                            },
                            testTag = "drawer_favourites_strip"
                        )
                    }

                    // Recently Opened Strip
                    if (recentApps.isNotEmpty()) {
                        AppDrawerHorizontalStrip(
                            title = stringResource(R.string.drawer_recent_title),
                            icon = AutoDeckKiaNavGlyphs.history(),
                            apps = recentApps,
                            shortcutByPackage = shortcutByPackage,
                            onAppClick = onAppClick,
                            testTag = "drawer_recent_strip"
                        )
                    }

                    // Frequently Used Strip
                    if (frequentApps.isNotEmpty()) {
                        AppDrawerHorizontalStrip(
                            title = stringResource(R.string.drawer_frequent_title),
                            icon = AutoDeckKiaNavGlyphs.trip(filled = true),
                            apps = frequentApps,
                            shortcutByPackage = shortcutByPackage,
                            onAppClick = onAppClick,
                            testTag = "drawer_frequent_strip"
                        )
                    }

                    // Section Header + Page Indicator
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (pages.size > 1) {
                                Text(
                                    text = stringResource(
                                        R.string.drawer_page_indicator_format,
                                        pagerState.currentPage + 1,
                                        pages.size
                                    ),
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = palette.textSecondary
                                )
                            }
                            Text(
                                text = stringResource(R.string.drawer_app_count, filteredApps.size),
                                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                color = palette.textSecondary,
                                modifier = Modifier.testTag("drawer_app_count_text")
                            )
                        }
                    }

                    // Multi-Page Horizontal Pager Grid
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("drawer_apps_grid")
                    ) { pageIndex ->
                        val pageApps = pages.getOrElse(pageIndex) { emptyList() }
                        val pageRows = pageApps.chunked(columnCount)
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(if (isWideScreen) 14.dp else 10.dp)
                        ) {
                            pageRows.forEach { rowApps ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(if (isWideScreen) 14.dp else 10.dp)
                                ) {
                                    rowApps.forEach { app ->
                                        Box(modifier = Modifier.weight(1f)) {
                                            AppDrawerTile(
                                                app = app,
                                                customShortcut = shortcutByPackage[app.packageName],
                                                isFavorite = app.packageName in orderedFavoritePackages,
                                                isHidden = app.packageName in hiddenAppPackages,
                                                isOrganizeMode = false,
                                                onClick = { onAppClick(app) },
                                                onToggleFavorite = { onToggleFavorite(app.packageName) },
                                                onToggleHidden = { onToggleHidden(app.packageName) },
                                                onCustomizeShortcut = {
                                                    shortcutDialogTargetApp = app
                                                    showShortcutDialog = true
                                                }
                                            )
                                        }
                                    }
                                    repeat(columnCount - rowApps.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }

                    // Clickable Page Indicator Dots
                    if (pages.size > 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("drawer_pager_dots"),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            repeat(pages.size) { index ->
                                val selected = pagerState.currentPage == index
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable {
                                            playUiClick()
                                            coroutineScope.launch { pagerState.animateScrollToPage(index) }
                                        }
                                        .padding(6.dp)
                                        .testTag("drawer_page_dot_$index"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(if (selected) 24.dp else 8.dp)
                                            .height(8.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (selected) palette.accent else palette.textSecondary.copy(alpha = 0.4f)
                                            )
                                    )
                                }
                            }
                        }
                    }

                    OemHorizontalAccentDivider()

                    AppDrawerSettingsRow(
                        title = stringResource(R.string.drawer_android_settings_title),
                        subtitle = stringResource(R.string.drawer_android_settings_desc),
                        icon = AutoDeckKiaNavGlyphs.settings(),
                        testTag = "drawer_android_settings_button",
                        onClick = onAndroidSettingsClick
                    )

                    AppDrawerSettingsRow(
                        title = stringResource(R.string.drawer_autodeck_settings_title),
                        subtitle = stringResource(R.string.drawer_autodeck_settings_desc),
                        icon = AutoDeckKiaNavGlyphs.tune(),
                        testTag = "drawer_autodeck_settings_button",
                        onClick = onAutoDeckSettingsClick
                    )
                }
            } else {
                // Scrollable grid for Search, Organize Mode, Loading, or Empty states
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
                    if (isOrganizeMode) {
                        item(
                            key = "organize_favorites_strip",
                            span = { GridItemSpan(maxLineSpan) }
                        ) {
                            AppDrawerOrganizeFavoritesRow(
                                favoriteApps = favoriteApps,
                                shortcutByPackage = shortcutByPackage,
                                onMoveFavorite = { pkg, delta ->
                                    onMoveFavorite(pkg, delta)
                                    onMovePersonalShortcut(pkg, delta)
                                },
                                onToggleFavorite = onToggleFavorite,
                                onCustomizeShortcut = { app ->
                                    shortcutDialogTargetApp = app
                                    showShortcutDialog = true
                                },
                                onAddShortcutClick = if (installedApps.isNotEmpty()) {
                                    {
                                        shortcutDialogTargetApp = null
                                        showShortcutDialog = true
                                    }
                                } else {
                                    null
                                }
                            )
                        }
                    }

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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (isOrganizeMode && hiddenAppPackages.isNotEmpty()) {
                                    TextButton(
                                        onClick = {
                                            playUiClick()
                                            showHiddenInOrganize = !showHiddenInOrganize
                                        },
                                        modifier = Modifier.testTag("drawer_toggle_show_hidden_button")
                                    ) {
                                        Text(
                                            text = if (showHiddenInOrganize) {
                                                stringResource(R.string.drawer_hide_hidden)
                                            } else {
                                                stringResource(R.string.drawer_show_hidden, hiddenAppPackages.size)
                                            },
                                            color = palette.accent,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                                if (!isLoadingApps) {
                                    val countText = if (searchQuery.isBlank()) {
                                        stringResource(R.string.drawer_app_count, filteredApps.size)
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
                    }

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
                                customShortcut = shortcutByPackage[app.packageName],
                                isFavorite = app.packageName in orderedFavoritePackages,
                                isHidden = app.packageName in hiddenAppPackages,
                                isOrganizeMode = isOrganizeMode,
                                onClick = { onAppClick(app) },
                                onToggleFavorite = { onToggleFavorite(app.packageName) },
                                onToggleHidden = { onToggleHidden(app.packageName) },
                                onCustomizeShortcut = {
                                    shortcutDialogTargetApp = app
                                    showShortcutDialog = true
                                }
                            )
                        }
                    }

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

                    item(
                        key = "section_b_android_settings",
                        span = { GridItemSpan(maxLineSpan) }
                    ) {
                        AppDrawerSettingsRow(
                            title = stringResource(R.string.drawer_android_settings_title),
                            subtitle = stringResource(R.string.drawer_android_settings_desc),
                            icon = AutoDeckKiaNavGlyphs.settings(),
                            testTag = "drawer_android_settings_button",
                            onClick = onAndroidSettingsClick
                        )
                    }

                    item(
                        key = "section_c_autodeck_settings",
                        span = { GridItemSpan(maxLineSpan) }
                    ) {
                        AppDrawerSettingsRow(
                            title = stringResource(R.string.drawer_autodeck_settings_title),
                            subtitle = stringResource(R.string.drawer_autodeck_settings_desc),
                            icon = AutoDeckKiaNavGlyphs.tune(),
                            testTag = "drawer_autodeck_settings_button",
                            onClick = onAutoDeckSettingsClick
                        )
                    }
                }
            }
        }
    }

    if (showShortcutDialog && installedApps.isNotEmpty()) {
        PersonalShortcutDialog(
            installedApps = installedApps,
            initialApp = shortcutDialogTargetApp,
            existingShortcut = shortcutDialogTargetApp?.let { shortcutByPackage[it.packageName] },
            onDismiss = { showShortcutDialog = false },
            onSave = { pkg, customName, iconKey ->
                onSavePersonalShortcut(pkg, customName, iconKey)
                showShortcutDialog = false
            },
            onRemove = { pkg ->
                onRemovePersonalShortcut(pkg)
                showShortcutDialog = false
            }
        )
    }
}

@Composable
private fun AppDrawerHorizontalStrip(
    title: String,
    icon: ImageVector,
    apps: List<InstalledApp>,
    onAppClick: (InstalledApp) -> Unit,
    testTag: String,
    shortcutByPackage: Map<String, PersonalAppShortcut> = emptyMap(),
    onAddShortcutClick: (() -> Unit)? = null
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
            }
            if (onAddShortcutClick != null) {
                TextButton(
                    onClick = {
                        playUiClick()
                        onAddShortcutClick()
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("drawer_add_shortcut_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.add(),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.drawer_add_shortcut),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accent
                    )
                }
            }
        }
        if (apps.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(items = apps, key = { "strip_${testTag}_${it.uniqueKey}" }) { app ->
                    val shortcut = shortcutByPackage[app.packageName]
                    val displayLabel = shortcut?.resolvedLabel(app.label) ?: app.label
                    val customIconKey = shortcut?.iconKey ?: ShortcutIconKey.DEFAULT_APP
                    Surface(
                        onClick = {
                            playUiClick()
                            onAppClick(app)
                        },
                        color = palette.panelMid,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("${testTag}_app_${app.packageName}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (customIconKey != ShortcutIconKey.DEFAULT_APP) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(palette.accentContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = customIconKey.toVector(),
                                        contentDescription = displayLabel,
                                        tint = palette.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else {
                                AppDrawableIcon(
                                    drawable = app.icon,
                                    contentDescription = displayLabel,
                                    cacheKey = app.uniqueKey,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Text(
                                text = displayLabel,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppDrawerOrganizeFavoritesRow(
    favoriteApps: List<InstalledApp>,
    shortcutByPackage: Map<String, PersonalAppShortcut>,
    onMoveFavorite: (String, Int) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onCustomizeShortcut: (InstalledApp) -> Unit,
    onAddShortcutClick: (() -> Unit)?
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.panelMid.copy(alpha = 0.72f))
            .border(1.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.drawer_favourites_title),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )
            if (onAddShortcutClick != null) {
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onAddShortcutClick()
                    },
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("drawer_add_shortcut_button")
                ) {
                    Icon(AutoDeckKiaNavGlyphs.add(), contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.drawer_add_shortcut), color = palette.accent)
                }
            }
        }
        if (favoriteApps.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(items = favoriteApps, key = { "org_fav_${it.uniqueKey}" }) { app ->
                    val shortcut = shortcutByPackage[app.packageName]
                    val displayLabel = shortcut?.resolvedLabel(app.label) ?: app.label
                    Surface(
                        color = palette.panelElevated,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, palette.borderSubtle)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    playUiClick()
                                    onMoveFavorite(app.packageName, -1)
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("drawer_fav_move_left_${app.packageName}")
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaNavGlyphs.chevronLeft(),
                                    contentDescription = stringResource(R.string.drawer_cd_move_left),
                                    tint = palette.iconPrimary
                                )
                            }
                            if (shortcut != null && shortcut.iconKey != ShortcutIconKey.DEFAULT_APP) {
                                Icon(
                                    imageVector = shortcut.iconKey.toVector(),
                                    contentDescription = displayLabel,
                                    tint = palette.accent,
                                    modifier = Modifier.size(22.dp)
                                )
                            } else {
                                AppDrawableIcon(
                                    drawable = app.icon,
                                    contentDescription = displayLabel,
                                    cacheKey = app.uniqueKey,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Text(
                                text = displayLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textPrimary,
                                maxLines = 1
                            )
                            IconButton(
                                onClick = {
                                    playUiClick()
                                    onCustomizeShortcut(app)
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("drawer_fav_edit_${app.packageName}")
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaNavGlyphs.edit(),
                                    contentDescription = stringResource(R.string.drawer_cd_customize_shortcut),
                                    tint = palette.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    playUiClick()
                                    onMoveFavorite(app.packageName, 1)
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("drawer_fav_move_right_${app.packageName}")
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaNavGlyphs.chevronRight(),
                                    contentDescription = stringResource(R.string.drawer_cd_move_right),
                                    tint = palette.iconPrimary
                                )
                            }
                            IconButton(
                                onClick = {
                                    playUiClick()
                                    onToggleFavorite(app.packageName)
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("drawer_fav_unpin_${app.packageName}")
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaNavGlyphs.star(filled = true),
                                    contentDescription = stringResource(R.string.drawer_cd_pin_fav),
                                    tint = palette.accent
                                )
                            }
                        }
                    }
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
    isOrganizeMode: Boolean,
    onToggleOrganizeMode: () -> Unit,
    onOpenDriveMode: () -> Unit,
    onOpenSplitScreen: () -> Unit,
    isWideScreen: Boolean,
    isCompactHeight: Boolean,
    horizontalPad: androidx.compose.ui.unit.Dp
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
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
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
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
                    imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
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

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenSplitScreen()
                },
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("drawer_split_screen_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.layers(),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(stringResource(R.string.split_screen_entry_short), maxLines = 1)
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenDriveMode()
                },
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("drawer_drive_mode_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.car(),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(stringResource(R.string.drive_mode_title), maxLines = 1)
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    onToggleOrganizeMode()
                },
                border = BorderStroke(
                    1.dp,
                    if (isOrganizeMode) palette.accent else palette.borderSubtle
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (isOrganizeMode) palette.accentContainer else Color.Transparent,
                    contentColor = palette.textPrimary
                ),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("drawer_organize_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.edit(),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = stringResource(
                        if (isOrganizeMode) R.string.drawer_done_action else R.string.drawer_organize_action
                    ),
                    maxLines = 1
                )
            }

            if (isWideScreen) {
                AppDrawerSearchField(
                    query = searchQuery,
                    onQueryChange = onSearchQueryChange,
                    modifier = Modifier.width(260.dp)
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
                imageVector = AutoDeckKiaNavGlyphs.search(),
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
                        imageVector = AutoDeckKiaNavGlyphs.close(),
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
    customShortcut: PersonalAppShortcut? = null,
    isFavorite: Boolean,
    isHidden: Boolean,
    isOrganizeMode: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleHidden: () -> Unit,
    onCustomizeShortcut: () -> Unit = {}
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
    val displayLabel = customShortcut?.resolvedLabel(app.label) ?: app.label

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = tileMinHeightDp)
            .minimumInteractiveComponentSize()
            .alpha(if (isHidden) 0.48f else 1f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(Brush.verticalGradient(listOf(palette.panelTop, palette.panelBottom)))
            .border(
                BorderStroke(
                    width = if (isFavorite) 1.5.dp else 1.dp,
                    color = if (isFavorite) palette.accent.copy(alpha = 0.65f) else palette.borderSubtle
                ),
                shape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = palette.accent.copy(alpha = 0.24f)),
                onClick = {
                    playUiClick()
                    if (isOrganizeMode) {
                        onToggleFavorite()
                    } else {
                        onClick()
                    }
                }
            )
            .padding(horizontal = 10.dp, vertical = 12.dp)
            .testTag("drawer_app_${app.packageName}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (isOrganizeMode) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        playUiClick()
                        onToggleFavorite()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("drawer_pin_button_${app.packageName}")
                ) {
                    Icon(
                        imageVector = if (isFavorite) AutoDeckKiaNavGlyphs.star(filled = true) else AutoDeckKiaNavGlyphs.star(filled = false),
                        contentDescription = stringResource(R.string.drawer_cd_pin_fav),
                        tint = if (isFavorite) palette.accent else palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = {
                        playUiClick()
                        onCustomizeShortcut()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("drawer_customize_shortcut_${app.packageName}")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.edit(),
                        contentDescription = stringResource(R.string.drawer_cd_customize_shortcut),
                        tint = palette.accent,
                        modifier = Modifier.size(17.dp)
                    )
                }
                IconButton(
                    onClick = {
                        playUiClick()
                        onToggleHidden()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("drawer_hide_button_${app.packageName}")
                ) {
                    Icon(
                        imageVector = if (isHidden) AutoDeckKiaNavGlyphs.visibility(visible = false) else AutoDeckKiaNavGlyphs.visibility(visible = true),
                        contentDescription = stringResource(R.string.drawer_cd_toggle_hide),
                        tint = if (isHidden) palette.errorCoral else palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        if (customShortcut != null && customShortcut.iconKey != ShortcutIconKey.DEFAULT_APP) {
            Box(
                modifier = Modifier
                    .size(iconSizeDp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.accentContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = customShortcut.iconKey.toVector(),
                    contentDescription = displayLabel,
                    tint = palette.accent,
                    modifier = Modifier.size(iconSizeDp * 0.56f)
                )
            }
        } else {
            AppDrawableIcon(
                drawable = app.icon,
                contentDescription = displayLabel,
                cacheKey = app.uniqueKey,
                modifier = Modifier.size(iconSizeDp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = displayLabel,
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
            imageVector = AutoDeckKiaNavGlyphs.chevronRight(),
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
