package com.example.ui.drawer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.launcher.InstalledApp
import com.example.launcher.PersonalAppShortcut
import com.example.launcher.ShortcutIconKey
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.StyledAppIcon
import com.example.ui.theme.LocalAutoDeckTheme

fun ShortcutIconKey.toVector(): ImageVector = when (this) {
    ShortcutIconKey.DEFAULT_APP -> AutoDeckKiaNavGlyphs.gridApps()
    ShortcutIconKey.NAVIGATION -> AutoDeckKiaNavGlyphs.navigation()
    ShortcutIconKey.MUSIC -> AutoDeckKiaVehicleMediaGlyphs.musicNote()
    ShortcutIconKey.PHONE -> AutoDeckKiaVehicleMediaGlyphs.phone()
    ShortcutIconKey.CAR -> AutoDeckKiaVehicleMediaGlyphs.car()
    ShortcutIconKey.VIDEO -> AutoDeckKiaVehicleMediaGlyphs.video()
    ShortcutIconKey.STAR -> AutoDeckKiaNavGlyphs.star(filled = true)
    ShortcutIconKey.BOLT -> AutoDeckKiaNavGlyphs.sparkles()
    ShortcutIconKey.WORK -> AutoDeckKiaVehicleMediaGlyphs.document()
    ShortcutIconKey.SHOPPING -> AutoDeckKiaVehicleMediaGlyphs.folder()
    ShortcutIconKey.SETTINGS -> AutoDeckKiaNavGlyphs.tune()
    ShortcutIconKey.SPARK -> AutoDeckKiaVehicleMediaGlyphs.mic()
}

@Composable
fun PersonalShortcutDialog(
    installedApps: List<InstalledApp>,
    initialApp: InstalledApp?,
    existingShortcut: PersonalAppShortcut?,
    onDismiss: () -> Unit,
    onSave: (packageName: String, customName: String, iconKey: ShortcutIconKey) -> Unit,
    onRemove: (packageName: String) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    var selectedPkg by remember(initialApp, existingShortcut) {
        mutableStateOf(
            initialApp?.packageName
                ?: existingShortcut?.packageName
                ?: installedApps.firstOrNull()?.packageName.orEmpty()
        )
    }
    val selectedApp = installedApps.firstOrNull { it.packageName == selectedPkg }
    var customName by remember(selectedPkg, existingShortcut) {
        mutableStateOf(existingShortcut?.takeIf { it.packageName == selectedPkg }?.customName.orEmpty())
    }
    var selectedIconKey by remember(selectedPkg, existingShortcut) {
        mutableStateOf(
            existingShortcut?.takeIf { it.packageName == selectedPkg }?.iconKey
                ?: ShortcutIconKey.DEFAULT_APP
        )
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
                .fillMaxWidth(0.76f)
                .widthIn(max = 580.dp)
                .testTag("shortcut_custom_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.shortcut_dialog_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.close(),
                            contentDescription = stringResource(R.string.cd_close),
                            tint = palette.textSecondary
                        )
                    }
                }

                // Target Application selector
                Text(
                    text = stringResource(R.string.shortcut_dialog_select_app),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textSecondary
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(installedApps, key = { it.uniqueKey }) { app ->
                        val isChosen = app.packageName == selectedPkg
                        Surface(
                            onClick = {
                                playUiClick()
                                selectedPkg = app.packageName
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isChosen) palette.accentContainer else palette.panelElevated,
                            border = BorderStroke(1.dp, if (isChosen) palette.accent else palette.borderSubtle),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("shortcut_pick_app_${app.packageName}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StyledAppIcon(
                                    drawable = app.icon,
                                    contentDescription = app.label,
                                    modifier = Modifier.size(26.dp)
                                )
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Custom Name field
                Text(
                    text = stringResource(R.string.shortcut_dialog_custom_name),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textSecondary
                )
                OutlinedTextField(
                    value = customName,
                    onValueChange = { if (it.length <= 40) customName = it },
                    placeholder = {
                        Text(
                            text = selectedApp?.label ?: stringResource(R.string.shortcut_dialog_custom_name_hint),
                            color = palette.textSecondary
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.borderSubtle,
                        focusedContainerColor = palette.panelElevated,
                        unfocusedContainerColor = palette.panelElevated,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shortcut_name_input")
                )

                // Icon Picker
                Text(
                    text = stringResource(R.string.shortcut_dialog_select_icon),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textSecondary
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ShortcutIconKey.entries, key = { it.key }) { iconKey ->
                        val selected = selectedIconKey == iconKey
                        Surface(
                            onClick = {
                                playUiClick()
                                selectedIconKey = iconKey
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) palette.accentContainer else palette.panelElevated,
                            border = BorderStroke(1.dp, if (selected) palette.accent else palette.borderSubtle),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("shortcut_icon_chip_${iconKey.key}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = iconKey.toVector(),
                                    contentDescription = iconKey.label,
                                    tint = if (selected) palette.accent else palette.iconPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = iconKey.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textPrimary
                                )
                            }
                        }
                    }
                }

                // Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (existingShortcut != null && selectedPkg.isNotBlank()) {
                        TextButton(
                            onClick = {
                                playUiClick()
                                onRemove(selectedPkg)
                            },
                            modifier = Modifier.testTag("shortcut_remove_button")
                        ) {
                            Text(
                                text = stringResource(R.string.shortcut_dialog_remove),
                                color = palette.errorCoral
                            )
                        }
                    } else {
                        Box(modifier = Modifier.width(1.dp))
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onDismiss,
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(stringResource(R.string.theme_action_cancel))
                        }
                        Button(
                            onClick = {
                                if (selectedPkg.isNotBlank()) {
                                    playUiClick()
                                    onSave(selectedPkg, customName, selectedIconKey)
                                }
                            },
                            enabled = selectedPkg.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.onAccent
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("shortcut_save_button")
                        ) {
                            Text(stringResource(R.string.shortcut_dialog_save))
                        }
                    }
                }
            }
        }
    }
}
