package com.example.ui.profiles

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.profiles.DriverProfile
import com.example.profiles.DriverProfileAccent
import com.example.profiles.DriverProfileIcon
import com.example.profiles.DriverProfilesStoreState
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.theme.LocalAutoDeckTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateOrEditDriverProfileDialog(
    editingProfile: DriverProfile?,
    onConfirm: (name: String, icon: DriverProfileIcon, accent: DriverProfileAccent, copyCurrentSetup: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val isEditing = editingProfile != null

    var nameDraft by remember(editingProfile?.id) {
        mutableStateOf(editingProfile?.name ?: "")
    }
    var selectedIcon by remember(editingProfile?.id) {
        mutableStateOf(editingProfile?.icon ?: DriverProfileIcon.DRIVER)
    }
    var selectedAccent by remember(editingProfile?.id) {
        mutableStateOf(editingProfile?.accent ?: DriverProfileAccent.COBALT)
    }
    var copyCurrentSetup by remember(editingProfile?.id) {
        mutableStateOf(true)
    }

    val cleanName = nameDraft.trim().take(DriverProfilesStoreState.MAX_NAME_LENGTH)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.testTag("driver_profile_editor_dialog"),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val badgeAccent = DriverProfileVisuals.accentColor(selectedAccent)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(badgeAccent.copy(alpha = 0.2f))
                ) {
                    Icon(
                        imageVector = DriverProfileVisuals.iconVector(selectedIcon, filled = true),
                        contentDescription = null,
                        tint = badgeAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = if (isEditing) {
                        stringResource(R.string.driver_profile_edit_title)
                    } else {
                        stringResource(R.string.driver_profile_create_title)
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it.take(DriverProfilesStoreState.MAX_NAME_LENGTH) },
                    singleLine = true,
                    label = { Text(stringResource(R.string.driver_profile_name_label)) },
                    placeholder = { Text(stringResource(R.string.driver_profile_name_placeholder)) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.borderSubtle,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary,
                        focusedLabelColor = palette.accent,
                        unfocusedLabelColor = palette.textSecondary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("driver_profile_name_input")
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.driver_profile_icon_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DriverProfileIcon.entries.forEach { icon ->
                            val selected = icon == selectedIcon
                            val ringColor = DriverProfileVisuals.accentColor(selectedAccent)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (selected) ringColor.copy(alpha = 0.2f) else palette.panelElevated
                                    )
                                    .clickable { selectedIcon = icon }
                                    .semantics { contentDescription = "Select icon ${icon.label}" }
                                    .testTag("driver_profile_icon_${icon.key}")
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = androidx.compose.ui.graphics.Color.Transparent,
                                    border = BorderStroke(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) ringColor else palette.borderSubtle
                                    ),
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = DriverProfileVisuals.iconVector(icon, filled = selected),
                                            contentDescription = null,
                                            tint = if (selected) ringColor else palette.textSecondary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.driver_profile_accent_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DriverProfileAccent.entries.forEach { accent ->
                            val selected = accent == selectedAccent
                            val swatch = DriverProfileVisuals.accentColor(accent)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable { selectedAccent = accent }
                                    .semantics { contentDescription = "Select badge color ${accent.label}" }
                                    .testTag("driver_profile_accent_${accent.key}")
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = swatch,
                                    border = BorderStroke(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) palette.textPrimary else palette.borderSubtle
                                    ),
                                    modifier = Modifier.size(if (selected) 32.dp else 26.dp)
                                ) {
                                    if (selected) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = AutoDeckKiaNavGlyphs.check(),
                                                contentDescription = null,
                                                tint = palette.onAccent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (!isEditing) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.panelElevated,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.driver_profile_copy_current_title),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = stringResource(R.string.driver_profile_copy_current_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Switch(
                                checked = copyCurrentSetup,
                                onCheckedChange = { copyCurrentSetup = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = palette.onAccent,
                                    checkedTrackColor = palette.accent
                                ),
                                modifier = Modifier.testTag("driver_profile_copy_current_switch")
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (cleanName.isNotBlank()) {
                        onConfirm(cleanName, selectedIcon, selectedAccent, copyCurrentSetup)
                    }
                },
                enabled = cleanName.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("driver_profile_dialog_save_button")
            ) {
                Text(
                    if (isEditing) {
                        stringResource(R.string.driver_profile_save_changes)
                    } else {
                        stringResource(R.string.driver_profile_create_action)
                    }
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("driver_profile_dialog_cancel_button")
            ) {
                Text(
                    text = stringResource(R.string.backup_centre_cancel),
                    color = palette.textSecondary
                )
            }
        }
    )
}

@Composable
fun DeleteDriverProfileConfirmDialog(
    profile: DriverProfile,
    isActive: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.testTag("driver_profile_delete_dialog"),
        icon = {
            Icon(
                imageVector = AutoDeckKiaNavGlyphs.delete(filled = true),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(28.dp)
            )
        },
        title = {
            Text(
                text = stringResource(R.string.driver_profile_delete_dialog_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Text(
                text = if (isActive) {
                    stringResource(R.string.driver_profile_delete_active_body, profile.name)
                } else {
                    stringResource(R.string.driver_profile_delete_body, profile.name)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("driver_profile_delete_confirm_button")
            ) {
                Text(stringResource(R.string.driver_profile_delete_action))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("driver_profile_delete_cancel_button")
            ) {
                Text(
                    text = stringResource(R.string.backup_centre_cancel),
                    color = palette.textSecondary
                )
            }
        }
    )
}
