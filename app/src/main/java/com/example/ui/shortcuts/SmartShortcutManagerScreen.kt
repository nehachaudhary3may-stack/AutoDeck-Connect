package com.example.ui.shortcuts

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.launcher.AutoDeckShortcutScreen
import com.example.launcher.InstalledApp
import com.example.launcher.ManagedShortcut
import com.example.launcher.ManagedShortcutKind
import com.example.launcher.ShortcutGroup
import com.example.launcher.SmartShortcutManagerConfig
import com.example.launcher.SmartShortcutManagerOps
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.icons.StyledAppIcon
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground

private const val FILTER_ALL = "__all__"
private const val FILTER_FAVORITES = "__favorites__"

@Composable
fun SmartShortcutManagerScreen(
    config: SmartShortcutManagerConfig,
    installedApps: List<InstalledApp>,
    onUpdateConfig: (SmartShortcutManagerConfig) -> Unit,
    onLaunchShortcut: (ManagedShortcut) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    var activeFilter by remember { mutableStateOf(FILTER_ALL) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingShortcut by remember { mutableStateOf<ManagedShortcut?>(null) }
    var showCreateGroupDialog by remember { mutableStateOf(false) }
    var renamingGroup by remember { mutableStateOf<ShortcutGroup?>(null) }
    var deletingGroup by remember { mutableStateOf<ShortcutGroup?>(null) }
    var showCleanupDialog by remember { mutableStateOf(false) }

    val cleanConfig = remember(config) { config.sanitized() }
    val groupMap = remember(cleanConfig.groups) { cleanConfig.groups.associateBy { it.id } }
    val uninstalledCount = remember(cleanConfig, installedApps) {
        cleanConfig.uninstalledShortcuts(installedApps).size
    }
    val favoriteCount = remember(cleanConfig) { cleanConfig.favorites().size }
    val existingTargetKeys = remember(cleanConfig) {
        cleanConfig.shortcuts.map { "${it.kind.key}:${it.targetId}" }.toSet()
    }

    val visibleShortcuts = remember(cleanConfig, activeFilter) {
        when (activeFilter) {
            FILTER_ALL -> cleanConfig.shortcuts
            FILTER_FAVORITES -> cleanConfig.favorites()
            else -> cleanConfig.shortcuts.filter { it.groupId == activeFilter }
        }
    }
    val selectedGroup = remember(cleanConfig.groups, activeFilter) {
        cleanConfig.groups.firstOrNull { it.id == activeFilter }
    }

    BackHandler(onBack = onBack)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .testTag("smart_shortcut_manager_screen")
    ) {
        ThemeDecorativeBackground(palette = palette, intensity = 0.6f)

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
                        .testTag("shortcut_manager_back_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                        contentDescription = stringResource(R.string.cd_back),
                        tint = palette.iconPrimary
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.shortcut_manager_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append("${cleanConfig.shortcuts.size} shortcuts")
                            append(" • $favoriteCount favourites")
                            if (uninstalledCount > 0) append(" • $uninstalledCount uninstalled")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (uninstalledCount > 0) palette.accent else palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (uninstalledCount > 0) {
                        OutlinedButton(
                            onClick = { playUiClick(); showCleanupDialog = true },
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("shortcut_manager_cleanup_button")
                        ) {
                            Icon(AutoDeckKiaNavGlyphs.delete(), contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Clean ($uninstalledCount)", maxLines = 1)
                        }
                    }

                    OutlinedButton(
                        onClick = { playUiClick(); showCreateGroupDialog = true },
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("shortcut_manager_new_group_button")
                    ) {
                        Icon(AutoDeckKiaVehicleMediaGlyphs.folder(), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("New Group", maxLines = 1)
                    }

                    Button(
                        onClick = { playUiClick(); showAddDialog = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("shortcut_manager_add_button")
                    ) {
                        Icon(AutoDeckKiaNavGlyphs.add(), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Shortcut", maxLines = 1)
                    }
                }
            }

            OemHorizontalAccentDivider()

            // Filter Chips Row (All, Favourites, Groups)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = activeFilter == FILTER_ALL,
                    onClick = { playUiClick(); activeFilter = FILTER_ALL },
                    label = { Text("All (${cleanConfig.shortcuts.size})", maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.accentContainer,
                        selectedLabelColor = palette.accent
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("shortcut_filter_all")
                )
                FilterChip(
                    selected = activeFilter == FILTER_FAVORITES,
                    onClick = { playUiClick(); activeFilter = FILTER_FAVORITES },
                    label = { Text("Favourites ($favoriteCount)", maxLines = 1) },
                    leadingIcon = {
                        Icon(
                            AutoDeckKiaNavGlyphs.star(filled = activeFilter == FILTER_FAVORITES),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.accentContainer,
                        selectedLabelColor = palette.accent
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("shortcut_filter_favorites")
                )
                cleanConfig.groups.forEach { grp ->
                    val count = cleanConfig.shortcuts.count { it.groupId == grp.id }
                    FilterChip(
                        selected = activeFilter == grp.id,
                        onClick = { playUiClick(); activeFilter = grp.id },
                        label = { Text("${grp.name} ($count)", maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accentContainer,
                            selectedLabelColor = palette.accent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("shortcut_filter_group_${grp.id}")
                    )
                }
            }

            // Contextual Group Actions when viewing a specific group
            if (selectedGroup != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Group: ${selectedGroup.name}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { playUiClick(); renamingGroup = selectedGroup },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("shortcut_group_rename_button")
                    ) {
                        Icon(AutoDeckKiaNavGlyphs.edit(), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Rename")
                    }
                    if (cleanConfig.groups.size > 1) {
                        TextButton(
                            onClick = { playUiClick(); deletingGroup = selectedGroup },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("shortcut_group_delete_button")
                        ) {
                            Icon(AutoDeckKiaNavGlyphs.delete(), contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Delete")
                        }
                    }
                }
            }

            // Shortcuts List or Honest Empty State
            if (visibleShortcuts.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = palette.panelMid,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag("shortcut_manager_empty_state")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.gridApps(),
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(Modifier.size(10.dp))
                        Text(
                            text = when (activeFilter) {
                                FILTER_FAVORITES -> "No favourite shortcuts yet"
                                FILTER_ALL -> "No shortcuts added yet"
                                else -> "No shortcuts in ${selectedGroup?.name ?: "this group"}"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Spacer(Modifier.size(6.dp))
                        Text(
                            text = "Add real installed applications or AutoDeck screens, organize them into groups, and pin them to Home Strip, Apps Page Bar, or Control Centre 2.0.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                        Spacer(Modifier.size(14.dp))
                        Button(
                            onClick = { playUiClick(); showAddDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.onAccent
                            ),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(AutoDeckKiaNavGlyphs.add(), contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add First Shortcut")
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag("shortcut_manager_list"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(visibleShortcuts, key = { _, item -> item.id }) { _, shortcut ->
                        val globalIndex = cleanConfig.shortcuts.indexOfFirst { it.id == shortcut.id }
                        val resolvedApp = cleanConfig.resolveInstalledApp(shortcut, installedApps)
                        val available = cleanConfig.isAvailable(shortcut, installedApps)
                        val groupName = groupMap[shortcut.groupId]?.name ?: "General"

                        ShortcutItemRow(
                            shortcut = shortcut,
                            resolvedApp = resolvedApp,
                            available = available,
                            groupName = groupName,
                            canMoveUp = globalIndex > 0,
                            canMoveDown = globalIndex >= 0 && globalIndex < cleanConfig.shortcuts.lastIndex,
                            onLaunch = {
                                playUiClick()
                                onLaunchShortcut(shortcut)
                            },
                            onToggleFavorite = {
                                playUiClick()
                                onUpdateConfig(SmartShortcutManagerOps.toggleFavorite(cleanConfig, shortcut.id))
                            },
                            onMoveUp = {
                                playUiClick()
                                onUpdateConfig(SmartShortcutManagerOps.moveShortcut(cleanConfig, shortcut.id, -1))
                            },
                            onMoveDown = {
                                playUiClick()
                                onUpdateConfig(SmartShortcutManagerOps.moveShortcut(cleanConfig, shortcut.id, 1))
                            },
                            onEdit = {
                                playUiClick()
                                editingShortcut = shortcut
                            },
                            onRemove = {
                                playUiClick()
                                onUpdateConfig(SmartShortcutManagerOps.removeShortcut(cleanConfig, shortcut.id))
                            }
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddShortcutPickerDialog(
            installedApps = installedApps,
            existingKeys = existingTargetKeys,
            groups = cleanConfig.groups,
            defaultGroupId = selectedGroup?.id ?: cleanConfig.groups.first().id,
            onAdd = { kind, targetId, label, groupId, isFav, areas ->
                onUpdateConfig(
                    SmartShortcutManagerOps.addShortcut(
                        config = cleanConfig,
                        kind = kind,
                        targetId = targetId,
                        label = label,
                        groupId = groupId,
                        isFavorite = isFav,
                        dashboardAreas = areas
                    )
                )
            },
            onDismiss = { showAddDialog = false }
        )
    }

    editingShortcut?.let { shortcut ->
        EditShortcutDialog(
            shortcut = shortcut,
            groups = cleanConfig.groups,
            onSave = { label, groupId, isFav, areas ->
                onUpdateConfig(
                    SmartShortcutManagerOps.updateShortcut(
                        config = cleanConfig,
                        shortcutId = shortcut.id,
                        label = label,
                        groupId = groupId,
                        isFavorite = isFav,
                        dashboardAreas = areas
                    )
                )
            },
            onDelete = {
                onUpdateConfig(SmartShortcutManagerOps.removeShortcut(cleanConfig, shortcut.id))
            },
            onDismiss = { editingShortcut = null }
        )
    }

    if (showCreateGroupDialog) {
        ShortcutGroupNameDialog(
            title = "Create Shortcut Group",
            initialName = "",
            confirmLabel = "Create",
            onConfirm = { name ->
                onUpdateConfig(SmartShortcutManagerOps.addGroup(cleanConfig, name))
            },
            onDismiss = { showCreateGroupDialog = false }
        )
    }

    renamingGroup?.let { group ->
        ShortcutGroupNameDialog(
            title = "Rename Group",
            initialName = group.name,
            confirmLabel = "Save",
            onConfirm = { newName ->
                onUpdateConfig(SmartShortcutManagerOps.renameGroup(cleanConfig, group.id, newName))
            },
            onDismiss = { renamingGroup = null }
        )
    }

    deletingGroup?.let { group ->
        AlertDialog(
            onDismissRequest = { deletingGroup = null },
            containerColor = palette.panelMid,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            modifier = Modifier.testTag("shortcut_delete_group_dialog"),
            title = { Text("Delete \"${group.name}\"?") },
            text = { Text("Shortcuts inside this group will be moved to another group so nothing is lost.") },
            confirmButton = {
                Button(
                    onClick = {
                        playUiClick()
                        onUpdateConfig(SmartShortcutManagerOps.deleteGroup(cleanConfig, group.id))
                        activeFilter = FILTER_ALL
                        deletingGroup = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("shortcut_delete_group_confirm")
                ) { Text("Delete Group") }
            },
            dismissButton = {
                TextButton(onClick = { deletingGroup = null }, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showCleanupDialog) {
        AlertDialog(
            onDismissRequest = { showCleanupDialog = false },
            containerColor = palette.panelMid,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            modifier = Modifier.testTag("shortcut_cleanup_dialog"),
            title = { Text("Remove Uninstalled Apps?") },
            text = { Text("Removes $uninstalledCount shortcut(s) whose applications are no longer installed on this device.") },
            confirmButton = {
                Button(
                    onClick = {
                        playUiClick()
                        onUpdateConfig(SmartShortcutManagerOps.removeUninstalled(cleanConfig, installedApps))
                        showCleanupDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("shortcut_cleanup_confirm")
                ) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { showCleanupDialog = false }, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ShortcutItemRow(
    shortcut: ManagedShortcut,
    resolvedApp: InstalledApp?,
    available: Boolean,
    groupName: String,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onLaunch: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEdit: () -> Unit,
    onRemove: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val screen = remember(shortcut.targetId) {
        if (shortcut.kind == ManagedShortcutKind.AUTODECK_SCREEN) {
            AutoDeckShortcutScreen.fromKey(shortcut.targetId)
        } else null
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.panelMid,
        border = BorderStroke(
            1.dp,
            if (!available) palette.accent.copy(alpha = 0.55f) else palette.borderSubtle
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("shortcut_row_${shortcut.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (resolvedApp != null) {
                StyledAppIcon(
                    drawable = resolvedApp.icon,
                    contentDescription = shortcut.label,
                    cacheKey = resolvedApp.packageName,
                    modifier = Modifier.size(38.dp)
                )
            } else if (screen != null) {
                Icon(
                    imageVector = screenGlyph(screen),
                    contentDescription = shortcut.label,
                    tint = palette.accent,
                    modifier = Modifier.size(28.dp)
                )
            } else {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.warning(filled = true),
                    contentDescription = "Uninstalled app",
                    tint = palette.accent,
                    modifier = Modifier.size(28.dp)
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .alpha(if (available) 1f else 0.75f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = shortcut.label,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!available) {
                        Text(
                            text = "UNINSTALLED",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = palette.accent,
                            modifier = Modifier.testTag("shortcut_uninstalled_badge_${shortcut.id}")
                        )
                    }
                }
                val areasText = if (shortcut.dashboardAreas.isEmpty()) {
                    "Manager only"
                } else {
                    shortcut.dashboardAreas.joinToString(", ") { it.label }
                }
                val kindLabel = if (shortcut.kind == ManagedShortcutKind.INSTALLED_APP) "App" else "AutoDeck"
                Text(
                    text = "$kindLabel • $groupName • $areasText",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("shortcut_fav_${shortcut.id}")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.star(filled = shortcut.isFavorite),
                    contentDescription = "Toggle favourite",
                    tint = if (shortcut.isFavorite) palette.accent else palette.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(
                onClick = onMoveUp,
                enabled = canMoveUp,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("shortcut_up_${shortcut.id}")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.chevronUp(),
                    contentDescription = "Move up",
                    tint = if (canMoveUp) palette.iconPrimary else palette.textSecondary.copy(alpha = 0.35f),
                    modifier = Modifier.size(18.dp)
                )
            }

            IconButton(
                onClick = onMoveDown,
                enabled = canMoveDown,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("shortcut_down_${shortcut.id}")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.chevronDown(),
                    contentDescription = "Move down",
                    tint = if (canMoveDown) palette.iconPrimary else palette.textSecondary.copy(alpha = 0.35f),
                    modifier = Modifier.size(18.dp)
                )
            }

            IconButton(
                onClick = onEdit,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("shortcut_edit_${shortcut.id}")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.edit(),
                    contentDescription = "Edit shortcut",
                    tint = palette.iconPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }

            if (available) {
                TextButton(
                    onClick = onLaunch,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("shortcut_open_${shortcut.id}")
                ) {
                    Text("Open", color = palette.accent)
                }
            } else {
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("shortcut_remove_${shortcut.id}")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.delete(),
                        contentDescription = "Remove uninstalled shortcut",
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

internal fun screenGlyph(screen: AutoDeckShortcutScreen): ImageVector = when (screen) {
    AutoDeckShortcutScreen.MAPS -> AutoDeckKiaNavGlyphs.map(filled = true)
    AutoDeckShortcutScreen.USB_MUSIC -> AutoDeckKiaVehicleMediaGlyphs.musicNote(filled = true)
    AutoDeckShortcutScreen.VIDEO_PLAYER -> AutoDeckKiaVehicleMediaGlyphs.musicNote()
    AutoDeckShortcutScreen.TRIP_COMPUTER -> AutoDeckKiaNavGlyphs.navigation()
    AutoDeckShortcutScreen.JOURNEY_JOURNAL -> AutoDeckKiaNavGlyphs.history()
    AutoDeckShortcutScreen.COMPASS -> AutoDeckKiaNavGlyphs.navigation(filled = true)
    AutoDeckShortcutScreen.EQUALIZER -> AutoDeckKiaNavGlyphs.tune()
    AutoDeckShortcutScreen.VEHICLE_CARE -> AutoDeckKiaVehicleMediaGlyphs.car(filled = true)
    AutoDeckShortcutScreen.DOCUMENT_CENTRE -> AutoDeckKiaVehicleMediaGlyphs.folder(filled = true)
    AutoDeckShortcutScreen.MILEAGE_STUDIO -> AutoDeckKiaNavGlyphs.info()
    AutoDeckShortcutScreen.BUDGET_DASHBOARD -> AutoDeckKiaNavGlyphs.info(filled = true)
    AutoDeckShortcutScreen.WEATHER_CENTRE -> AutoDeckKiaVehicleMediaGlyphs.sun(filled = true)
    AutoDeckShortcutScreen.PARKING_CENTRE -> AutoDeckKiaVehicleMediaGlyphs.car()
    AutoDeckShortcutScreen.PARKING_MEMORY -> AutoDeckKiaNavGlyphs.locationPin(filled = true)
    AutoDeckShortcutScreen.PHOTO_GALLERY -> AutoDeckKiaNavGlyphs.image(filled = true)
    AutoDeckShortcutScreen.MEDIA_LIBRARY -> AutoDeckKiaVehicleMediaGlyphs.musicNote(filled = true)
    AutoDeckShortcutScreen.STARTUP_STUDIO -> AutoDeckKiaVehicleMediaGlyphs.car(filled = true)
    AutoDeckShortcutScreen.THEME_GALLERY -> AutoDeckKiaNavGlyphs.palette(filled = true)
    AutoDeckShortcutScreen.PERFORMANCE_CENTRE -> AutoDeckKiaNavGlyphs.info(filled = true)
    AutoDeckShortcutScreen.VOICE_CUSTOMIZER -> AutoDeckKiaVehicleMediaGlyphs.mic()
    AutoDeckShortcutScreen.PASSENGER_MODE -> AutoDeckKiaVehicleMediaGlyphs.musicNote(filled = true)
    AutoDeckShortcutScreen.DRIVING_REMINDERS -> AutoDeckKiaVehicleMediaGlyphs.bell(muted = false)
    AutoDeckShortcutScreen.GLOBAL_SEARCH -> AutoDeckKiaNavGlyphs.search()
    AutoDeckShortcutScreen.APP_USAGE_DASHBOARD -> AutoDeckKiaNavGlyphs.history()
    AutoDeckShortcutScreen.DEVICE_MANAGER -> AutoDeckKiaVehicleMediaGlyphs.usb()
    AutoDeckShortcutScreen.SPLIT_SCREEN -> AutoDeckKiaNavGlyphs.layers()
    AutoDeckShortcutScreen.WIDGET_STUDIO -> AutoDeckKiaNavGlyphs.widgets()
    AutoDeckShortcutScreen.DRIVING_MODES -> AutoDeckKiaVehicleMediaGlyphs.car(filled = true)
    AutoDeckShortcutScreen.AMBIENT_STUDIO -> AutoDeckKiaNavGlyphs.palette(filled = true)
    AutoDeckShortcutScreen.USB_FILE_CENTRE -> AutoDeckKiaVehicleMediaGlyphs.usb()
    AutoDeckShortcutScreen.AUTOMATION_STUDIO -> AutoDeckKiaNavGlyphs.layers(filled = true)
    AutoDeckShortcutScreen.LAYOUT_SWITCHER -> AutoDeckKiaNavGlyphs.gridApps()
    AutoDeckShortcutScreen.DASHBOARD_STUDIO -> AutoDeckKiaNavGlyphs.widgets()
    AutoDeckShortcutScreen.RECENT_ACTIVITY -> AutoDeckKiaNavGlyphs.history()
    AutoDeckShortcutScreen.WALLPAPER_STUDIO -> AutoDeckKiaNavGlyphs.image(filled = true)
    AutoDeckShortcutScreen.FUEL_FINDER -> AutoDeckKiaVehicleMediaGlyphs.fuel()
    AutoDeckShortcutScreen.EMERGENCY_INFO -> AutoDeckKiaNavGlyphs.shield(filled = true)
    AutoDeckShortcutScreen.LAUNCHER_SETTINGS -> AutoDeckKiaNavGlyphs.settings(filled = true)
}
