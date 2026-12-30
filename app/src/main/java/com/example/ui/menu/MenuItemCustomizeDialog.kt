package com.example.ui.menu

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.icons.UniversalAutoDeckIcon
import com.example.ui.icons.UniversalIconMode
import com.example.ui.icons.UniversalIconRegistry
import com.example.ui.theme.LocalAutoDeckTheme

@Composable
fun MenuItemCustomizeDialog(
    titleLabel: String,
    defaultName: String,
    defaultIconKey: String,
    initialCustomName: String,
    initialIconKey: String,
    initialCustomImagePath: String,
    initialModeOverride: UniversalIconMode?,
    showHideAndPin: Boolean,
    initialHidden: Boolean = false,
    initialPinned: Boolean = false,
    onDismiss: () -> Unit,
    onPickCustomImage: (Uri) -> Unit,
    onSave: (
        customName: String,
        iconKey: String,
        modeOverride: UniversalIconMode?,
        isHidden: Boolean,
        isPinned: Boolean,
        clearCustomImage: Boolean
    ) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    var nameDraft by remember { mutableStateOf(initialCustomName) }
    var selectedIconKey by remember { mutableStateOf(initialIconKey.ifBlank { defaultIconKey }) }
    var selectedMode by remember { mutableStateOf(initialModeOverride) }
    var clearImage by remember { mutableStateOf(false) }
    var isHidden by remember { mutableStateOf(initialHidden) }
    var isPinned by remember { mutableStateOf(initialPinned) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            clearImage = false
            onPickCustomImage(uri)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.notificationCardBg,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                UniversalAutoDeckIcon(
                    iconKey = selectedIconKey,
                    contentDescription = titleLabel,
                    size = 46.dp,
                    isActive = true,
                    customImagePath = if (clearImage) null else initialCustomImagePath.takeIf { it.isNotBlank() },
                    modeOverride = selectedMode
                )
                Column {
                    Text(
                        text = "Customize Shortcut",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    Text(
                        text = defaultName,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it.take(36) },
                    singleLine = true,
                    label = { Text("Display Name (optional)") },
                    placeholder = { Text(defaultName) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("customize_shortcut_name_input")
                )

                Text(
                    text = "Icon Style",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textSecondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedMode == null,
                        onClick = { selectedMode = null },
                        label = { Text("Auto") }
                    )
                    UniversalIconMode.entries.forEach { mode ->
                        FilterChip(
                            selected = selectedMode == mode,
                            onClick = { selectedMode = mode },
                            label = { Text(mode.displayName) }
                        )
                    }
                }

                // Upload custom image via zero-permission Android Photo Picker
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            imagePicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("customize_shortcut_upload_icon_button")
                    ) {
                        Icon(AutoDeckKiaNavGlyphs.upload(), contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Upload Custom Icon")
                    }
                    if (initialCustomImagePath.isNotBlank() && !clearImage) {
                        OutlinedButton(
                            onClick = { clearImage = true },
                            border = BorderStroke(1.dp, palette.borderSubtle)
                        ) {
                            Icon(AutoDeckKiaNavGlyphs.delete(), contentDescription = "Remove custom icon", tint = palette.errorCoral)
                        }
                    }
                }

                Text(
                    text = "Universal Icon Set",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textSecondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    UniversalIconRegistry.allKeys.forEach { key ->
                        val isChosen = selectedIconKey == key
                        Surface(
                            color = if (isChosen) palette.accentContainer else palette.panelElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                width = if (isChosen) 1.5.dp else 1.dp,
                                color = if (isChosen) palette.accent else palette.borderSubtle
                            ),
                            modifier = Modifier.clickable {
                                selectedIconKey = key
                                clearImage = true
                            }
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                UniversalAutoDeckIcon(
                                    iconKey = key,
                                    contentDescription = UniversalIconRegistry.labelFor(key),
                                    size = 38.dp,
                                    isActive = isChosen,
                                    modeOverride = selectedMode ?: UniversalIconMode.OUTLINE
                                )
                            }
                        }
                    }
                }

                if (showHideAndPin) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Pin to Favourites", color = palette.textPrimary)
                        Switch(checked = isPinned, onCheckedChange = { isPinned = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Hide from Vehicle Menu", color = palette.textPrimary)
                        Switch(checked = isHidden, onCheckedChange = { isHidden = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        nameDraft.trim(),
                        selectedIconKey,
                        selectedMode,
                        isHidden,
                        isPinned,
                        clearImage
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier.testTag("customize_shortcut_save_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = palette.textSecondary)
            }
        }
    )
}
