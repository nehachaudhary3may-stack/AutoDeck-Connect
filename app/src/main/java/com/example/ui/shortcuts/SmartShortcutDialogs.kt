package com.example.ui.shortcuts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.launcher.AutoDeckShortcutScreen
import com.example.launcher.DashboardShortcutArea
import com.example.launcher.InstalledApp
import com.example.launcher.ManagedShortcut
import com.example.launcher.ManagedShortcutKind
import com.example.launcher.ShortcutGroup
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.StyledAppIcon
import com.example.ui.theme.LocalAutoDeckTheme

@Composable
fun AddShortcutPickerDialog(
    installedApps: List<InstalledApp>,
    existingKeys: Set<String>,
    groups: List<ShortcutGroup>,
    defaultGroupId: String,
    onAdd: (
        kind: ManagedShortcutKind,
        targetId: String,
        label: String,
        groupId: String,
        isFavorite: Boolean,
        areas: Set<DashboardShortcutArea>
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    var activeTab by remember { mutableStateOf(ManagedShortcutKind.INSTALLED_APP) }
    var search by remember { mutableStateOf("") }
    var selectedGroupId by remember(defaultGroupId, groups) {
        mutableStateOf(
            groups.firstOrNull { it.id == defaultGroupId }?.id ?: groups.firstOrNull()?.id.orEmpty()
        )
    }
    var markFavorite by remember { mutableStateOf(false) }
    var selectedAreas by remember { mutableStateOf(setOf(DashboardShortcutArea.CONTROL_CENTRE)) }

    val filteredApps = remember(installedApps, search) {
        val q = search.trim()
        val sorted = installedApps.sortedBy { it.label.lowercase() }
        if (q.isEmpty()) sorted
        else sorted.filter {
            it.label.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true)
        }
    }

    val filteredScreens = remember(search) {
        val q = search.trim()
        if (q.isEmpty()) AutoDeckShortcutScreen.entries
        else AutoDeckShortcutScreen.entries.filter {
            it.title.contains(q, ignoreCase = true) || it.subtitle.contains(q, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        modifier = Modifier.testTag("add_shortcut_dialog"),
        title = { Text("Add Shortcut") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = activeTab == ManagedShortcutKind.INSTALLED_APP,
                        onClick = { playUiClick(); activeTab = ManagedShortcutKind.INSTALLED_APP },
                        label = { Text("Installed Apps (${installedApps.size})", maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accentContainer,
                            selectedLabelColor = palette.accent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("add_shortcut_tab_apps")
                    )
                    FilterChip(
                        selected = activeTab == ManagedShortcutKind.AUTODECK_SCREEN,
                        onClick = { playUiClick(); activeTab = ManagedShortcutKind.AUTODECK_SCREEN },
                        label = { Text("AutoDeck (${AutoDeckShortcutScreen.entries.size})", maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accentContainer,
                            selectedLabelColor = palette.accent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("add_shortcut_tab_screens")
                    )
                }

                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    singleLine = true,
                    placeholder = { Text(if (activeTab == ManagedShortcutKind.INSTALLED_APP) "Search installed apps" else "Search AutoDeck screens") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_shortcut_search_input")
                )

                // Group & dashboard target pickers
                Text("Group", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    groups.forEach { grp ->
                        FilterChip(
                            selected = selectedGroupId == grp.id,
                            onClick = { playUiClick(); selectedGroupId = grp.id },
                            label = { Text(grp.name, maxLines = 1) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("add_shortcut_group_${grp.id}")
                        )
                    }
                }

                Text("Show on Dashboard Areas", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DashboardShortcutArea.entries.forEach { area ->
                        val active = area in selectedAreas
                        FilterChip(
                            selected = active,
                            onClick = {
                                playUiClick()
                                selectedAreas = if (active) selectedAreas - area else selectedAreas + area
                            },
                            label = { Text(area.label, maxLines = 1) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("add_shortcut_area_${area.key}")
                        )
                    }
                    FilterChip(
                        selected = markFavorite,
                        onClick = { playUiClick(); markFavorite = !markFavorite },
                        label = { Text("Favourite", maxLines = 1) },
                        leadingIcon = {
                            Icon(
                                AutoDeckKiaNavGlyphs.star(filled = markFavorite),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("add_shortcut_favorite_toggle")
                    )
                }

                if (activeTab == ManagedShortcutKind.INSTALLED_APP) {
                    if (filteredApps.isEmpty()) {
                        Text(
                            text = if (installedApps.isEmpty()) {
                                "No launchable installed applications were found on this device."
                            } else {
                                "No installed apps match \"$search\"."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(filteredApps, key = { it.uniqueKey }) { app ->
                                val targetKey = "${ManagedShortcutKind.INSTALLED_APP.key}:${app.packageName}"
                                val alreadyAdded = targetKey in existingKeys
                                Surface(
                                    onClick = {
                                        if (!alreadyAdded) {
                                            playUiClick()
                                            onAdd(
                                                ManagedShortcutKind.INSTALLED_APP,
                                                app.packageName,
                                                app.label,
                                                selectedGroupId,
                                                markFavorite,
                                                selectedAreas
                                            )
                                        }
                                    },
                                    enabled = !alreadyAdded,
                                    shape = RoundedCornerShape(12.dp),
                                    color = palette.panelElevated,
                                    border = BorderStroke(1.dp, palette.borderSubtle),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .testTag("pick_app_${app.packageName}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        StyledAppIcon(
                                            drawable = app.icon,
                                            contentDescription = app.label,
                                            cacheKey = app.packageName,
                                            modifier = Modifier.size(34.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = app.label,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = palette.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = app.packageName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = if (alreadyAdded) "Added" else "Add",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (alreadyAdded) palette.textSecondary else palette.accent
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filteredScreens, key = { it.key }) { screen ->
                            val targetKey = "${ManagedShortcutKind.AUTODECK_SCREEN.key}:${screen.key}"
                            val alreadyAdded = targetKey in existingKeys
                            Surface(
                                onClick = {
                                    if (!alreadyAdded) {
                                        playUiClick()
                                        onAdd(
                                            ManagedShortcutKind.AUTODECK_SCREEN,
                                            screen.key,
                                            screen.title,
                                            selectedGroupId,
                                            markFavorite,
                                            selectedAreas
                                        )
                                    }
                                },
                                enabled = !alreadyAdded,
                                shape = RoundedCornerShape(12.dp),
                                color = palette.panelElevated,
                                border = BorderStroke(1.dp, palette.borderSubtle),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("pick_screen_${screen.key}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = screenGlyph(screen),
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = screen.title,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = screen.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = if (alreadyAdded) "Added" else "Add",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (alreadyAdded) palette.textSecondary else palette.accent
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { playUiClick(); onDismiss() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) { Text("Done") }
        }
    )
}

@Composable
fun EditShortcutDialog(
    shortcut: ManagedShortcut,
    groups: List<ShortcutGroup>,
    onSave: (label: String, groupId: String, isFavorite: Boolean, areas: Set<DashboardShortcutArea>) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    var label by remember(shortcut.id) { mutableStateOf(shortcut.label) }
    var groupId by remember(shortcut.id) { mutableStateOf(shortcut.groupId) }
    var isFavorite by remember(shortcut.id) { mutableStateOf(shortcut.isFavorite) }
    var areas by remember(shortcut.id) { mutableStateOf(shortcut.dashboardAreas) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        modifier = Modifier.testTag("edit_shortcut_dialog"),
        title = { Text("Edit Shortcut") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it.take(36) },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_shortcut_label_input")
                )

                Text("Group", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    groups.forEach { grp ->
                        FilterChip(
                            selected = groupId == grp.id,
                            onClick = { playUiClick(); groupId = grp.id },
                            label = { Text(grp.name, maxLines = 1) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("edit_shortcut_group_${grp.id}")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Favourite Shortcut", color = palette.textPrimary)
                    Switch(
                        checked = isFavorite,
                        onCheckedChange = { isFavorite = it },
                        modifier = Modifier.testTag("edit_shortcut_favorite_switch")
                    )
                }

                Text("Dashboard Areas", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                DashboardShortcutArea.entries.forEach { area ->
                    val checked = area in areas
                    Surface(
                        onClick = {
                            playUiClick()
                            areas = if (checked) areas - area else areas + area
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = if (checked) palette.accentContainer else palette.panelElevated,
                        border = BorderStroke(1.dp, if (checked) palette.accent else palette.borderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("edit_shortcut_area_${area.key}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(area.label, color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
                                Text(area.subtitle, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                            }
                            Icon(
                                imageVector = if (checked) AutoDeckKiaNavGlyphs.checkCircle(filled = true) else AutoDeckKiaNavGlyphs.add(),
                                contentDescription = null,
                                tint = if (checked) palette.accent else palette.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = { playUiClick(); onDelete(); onDismiss() },
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("edit_shortcut_delete_button")
                ) {
                    Icon(AutoDeckKiaNavGlyphs.delete(), contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Remove Shortcut")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    playUiClick()
                    onSave(label, groupId, isFavorite, areas)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("edit_shortcut_save_button")
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.minimumInteractiveComponentSize()) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun ShortcutGroupNameDialog(
    title: String,
    initialName: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    var name by remember(initialName) { mutableStateOf(initialName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        modifier = Modifier.testTag("shortcut_group_dialog"),
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(28) },
                label = { Text("Group Name") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("shortcut_group_name_input")
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    playUiClick()
                    onConfirm(name.trim())
                    onDismiss()
                },
                enabled = name.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("shortcut_group_confirm_button")
            ) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.minimumInteractiveComponentSize()) {
                Text("Cancel")
            }
        }
    )
}
