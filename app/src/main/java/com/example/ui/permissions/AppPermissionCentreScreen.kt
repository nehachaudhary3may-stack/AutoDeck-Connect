package com.example.ui.permissions

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.permissions.AppPermissionCentreController
import com.example.permissions.AppPermissionCentreUiState
import com.example.permissions.PermissionCategory
import com.example.permissions.PermissionCentreTab
import com.example.permissions.PermissionSettingsTarget
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground

@Composable
fun AppPermissionCentreRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val controller = remember(context.applicationContext) {
        AppPermissionCentreController(context.applicationContext)
    }
    val uiState by controller.uiState.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        controller.refresh(showNotice = false)
    }

    DisposableEffect(controller) {
        onDispose { controller.destroy() }
    }

    AppPermissionCentreScreenContent(
        uiState = uiState,
        onSelectTab = { controller.selectTab(it) },
        onSelectCategory = { controller.selectCategoryFilter(it) },
        onSearchQueryChange = { controller.updateSearchQuery(it) },
        onToggleShowSystemApps = { controller.toggleShowSystemApps(it) },
        onSelectApp = { controller.selectApp(it) },
        onOpenAutoDeckPermissionSettings = { target ->
            controller.openPermissionSettings(context, target, context.packageName)
        },
        onOpenAppSettings = { pkg ->
            controller.openPermissionSettings(context, PermissionSettingsTarget.APP_DETAILS, pkg)
        },
        onRefresh = { controller.refresh(showNotice = true) },
        onDismissError = { controller.dismissError() },
        onDismissNotice = { controller.dismissNotice() },
        onBack = onBack,
        modifier = modifier
    )
}

@Composable
fun AppPermissionCentreScreenContent(
    uiState: AppPermissionCentreUiState,
    onSelectTab: (PermissionCentreTab) -> Unit,
    onSelectCategory: (PermissionCategory) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleShowSystemApps: (Boolean) -> Unit,
    onSelectApp: (String) -> Unit,
    onOpenAutoDeckPermissionSettings: (PermissionSettingsTarget) -> Unit,
    onOpenAppSettings: (String) -> Unit,
    onRefresh: () -> Unit,
    onDismissError: () -> Unit,
    onDismissNotice: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    BackHandler(onBack = onBack)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .testTag("permission_centre_screen")
    ) {
        ThemeDecorativeBackground(palette = palette, intensity = 0.6f)
        val isWide = maxWidth >= 780.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // OEM Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = { playUiClick(); onBack() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("permission_centre_back_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                        contentDescription = stringResource(R.string.cd_back),
                        tint = palette.iconPrimary
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.permission_centre_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val versionSubtitle = if (uiState.androidReleaseVersion.isNotBlank()) {
                        "Android ${uiState.androidReleaseVersion} • Managed via Android Settings"
                    } else {
                        stringResource(R.string.permission_centre_subtitle)
                    }
                    Text(
                        text = versionSubtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = { playUiClick(); onRefresh() },
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("permission_centre_refresh_button")
                ) {
                    Icon(AutoDeckKiaNavGlyphs.refresh(), contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Refresh", maxLines = 1)
                }
            }

            OemHorizontalAccentDivider()

            // Honest Android security notice banner
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.panelMid,
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("permission_security_notice")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.shield(filled = true),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.permission_centre_security_notice),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Error / Notice Banners
            uiState.errorMessage?.let { err ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.panelMid,
                    border = BorderStroke(1.dp, palette.warningAmber.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(err, style = MaterialTheme.typography.labelSmall, color = palette.warningAmber, modifier = Modifier.weight(1f))
                        TextButton(onClick = onDismissError, modifier = Modifier.minimumInteractiveComponentSize()) {
                            Text("Dismiss", color = palette.warningAmber)
                        }
                    }
                }
            }
            uiState.noticeMessage?.let { note ->
                if (uiState.errorMessage == null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = palette.panelMid,
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(note, style = MaterialTheme.typography.labelSmall, color = palette.textPrimary, modifier = Modifier.weight(1f))
                            TextButton(onClick = onDismissNotice, modifier = Modifier.minimumInteractiveComponentSize()) {
                                Text("OK", color = palette.accent)
                            }
                        }
                    }
                }
            }

            // Primary tab selector + Search bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PermissionCentreTab.entries.forEach { tab ->
                    FilterChip(
                        selected = uiState.activeTab == tab,
                        onClick = { playUiClick(); onSelectTab(tab) },
                        label = {
                            Text(
                                text = tab.label,
                                fontWeight = if (uiState.activeTab == tab) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accentContainer,
                            selectedLabelColor = palette.accent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("permission_tab_${tab.key}")
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                if (uiState.activeTab == PermissionCentreTab.INSTALLED_APPS) {
                    FilterChip(
                        selected = uiState.showSystemApps,
                        onClick = { playUiClick(); onToggleShowSystemApps(!uiState.showSystemApps) },
                        label = { Text("System Apps", maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accentContainer,
                            selectedLabelColor = palette.accent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("permission_show_system_chip")
                    )
                }
            }

            // Category filter chips & search
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val categories = if (uiState.activeTab == PermissionCentreTab.AUTODECK_STATUS) {
                        PermissionCategory.entries.filter { it != PermissionCategory.OTHER }
                    } else {
                        listOf(
                            PermissionCategory.ALL,
                            PermissionCategory.LOCATION,
                            PermissionCategory.MICROPHONE,
                            PermissionCategory.STORAGE,
                            PermissionCategory.PHONE,
                            PermissionCategory.CAMERA,
                            PermissionCategory.BLUETOOTH,
                            PermissionCategory.CALENDAR,
                            PermissionCategory.NOTIFICATIONS
                        )
                    }
                    categories.forEach { category ->
                        FilterChip(
                            selected = uiState.selectedCategoryFilter == category,
                            onClick = { playUiClick(); onSelectCategory(category) },
                            label = { Text(category.label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accentContainer,
                                selectedLabelColor = palette.accent
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("permission_filter_${category.key}")
                        )
                    }
                }
            }

            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = {
                    Text(
                        if (uiState.activeTab == PermissionCentreTab.AUTODECK_STATUS) {
                            stringResource(R.string.permission_centre_search_autodeck)
                        } else {
                            stringResource(R.string.permission_centre_search_apps)
                        }
                    )
                },
                singleLine = true,
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { onSearchQueryChange("") },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(AutoDeckKiaNavGlyphs.close(), contentDescription = "Clear search")
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("permission_search_input")
            )

            // Tab Content
            when (uiState.activeTab) {
                PermissionCentreTab.AUTODECK_STATUS -> {
                    val items = uiState.filteredAutoDeckPermissions
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("permission_autodeck_list"),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 12.dp)
                    ) {
                        item(key = "summary") {
                            PermissionStatusSummaryCard(uiState = uiState)
                        }
                        if (items.isEmpty()) {
                            item(key = "empty") {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = palette.panelMid,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "No permissions match the current filter.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.textSecondary,
                                        modifier = Modifier.padding(20.dp)
                                    )
                                }
                            }
                        } else {
                            items(items, key = { it.id }) { item ->
                                AutoDeckPermissionCard(
                                    item = item,
                                    onOpenSettings = { onOpenAutoDeckPermissionSettings(item.settingsTarget) }
                                )
                            }
                        }
                    }
                }

                PermissionCentreTab.INSTALLED_APPS -> {
                    val apps = uiState.filteredInstalledApps
                    val selected = uiState.selectedApp

                    if (uiState.isLoadingApps && apps.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(color = palette.accent)
                                Text(
                                    text = "Reading exposed app permissions from Android…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                        }
                    } else if (isWide) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = palette.panelMid,
                                border = BorderStroke(1.dp, palette.borderSubtle),
                                modifier = Modifier
                                    .weight(0.42f)
                                    .fillMaxHeight()
                            ) {
                                InstalledAppsListColumn(
                                    apps = apps,
                                    selectedPackage = selected?.packageName,
                                    onSelectApp = onSelectApp
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = palette.panelMid,
                                border = BorderStroke(1.dp, palette.borderSubtle),
                                modifier = Modifier
                                    .weight(0.58f)
                                    .fillMaxHeight()
                            ) {
                                if (selected != null) {
                                    InstalledAppDetailPanel(
                                        app = selected,
                                        onOpenAppSettings = { onOpenAppSettings(selected.packageName) },
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .verticalScroll(rememberScrollState())
                                            .padding(14.dp)
                                    )
                                } else {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "Select an app to inspect its exposed permissions.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.textSecondary
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = palette.panelMid,
                                border = BorderStroke(1.dp, palette.borderSubtle),
                                modifier = Modifier
                                    .weight(0.48f)
                                    .fillMaxWidth()
                            ) {
                                InstalledAppsListColumn(
                                    apps = apps,
                                    selectedPackage = selected?.packageName,
                                    onSelectApp = onSelectApp
                                )
                            }
                            if (selected != null) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = palette.panelMid,
                                    border = BorderStroke(1.dp, palette.borderSubtle),
                                    modifier = Modifier
                                        .weight(0.52f)
                                        .fillMaxWidth()
                                ) {
                                    InstalledAppDetailPanel(
                                        app = selected,
                                        onOpenAppSettings = { onOpenAppSettings(selected.packageName) },
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .verticalScroll(rememberScrollState())
                                            .padding(12.dp)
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

@Composable
private fun InstalledAppsListColumn(
    apps: List<com.example.permissions.InstalledAppPermissionInfo>,
    selectedPackage: String?,
    onSelectApp: (String) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    if (apps.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            Text(
                text = "No visible apps match this filter.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
        return
    }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp)
            .testTag("permission_installed_apps_list"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items(apps, key = { it.packageName }) { app ->
            InstalledAppListRow(
                app = app,
                isSelected = app.packageName == selectedPackage,
                onClick = { playUiClick(); onSelectApp(app.packageName) }
            )
        }
    }
}
