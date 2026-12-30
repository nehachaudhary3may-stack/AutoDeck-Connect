package com.example.ui.updates

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.updates.ImportedUpdatePackage
import com.example.updates.UpdateManifestCodec

/**
 * Step-by-step manual Android installation dialog.
 * Never bypasses Android permissions or attempts silent installation.
 */
@Composable
fun ManualInstallInstructionsDialog(
    importedPackage: ImportedUpdatePackage?,
    downloadPageUrl: String?,
    onOpenAppInfo: () -> Unit,
    onOpenUnknownAppsSettings: () -> Unit,
    onOpenDownloadPage: (String) -> Unit,
    onOpenBackupCentre: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = palette.panelTop,
            border = BorderStroke(1.dp, palette.borderSubtle),
            tonalElevation = 8.dp,
            modifier = Modifier
                .padding(horizontal = 24.dp, vertical = 20.dp)
                .widthIn(max = 620.dp)
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .testTag("manual_install_guide_dialog")
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.accent.copy(alpha = 0.16f))
                            .border(1.dp, palette.accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.shield(filled = true),
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.update_manual_dialog_title),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.update_manual_dialog_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            maxLines = 2
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (importedPackage != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.panelMid,
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = importedPackage.displayName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Version: ${importedPackage.archiveVersionName ?: "?"} (build ${importedPackage.archiveVersionCode ?: "?"}) • ${UpdateManifestCodec.formatBytes(importedPackage.fileSizeBytes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                                Text(
                                    text = "SHA-256: ${UpdateManifestCodec.shortFingerprint(importedPackage.sha256Hex)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.accent
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.accentContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.40f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.info(filled = true),
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = stringResource(R.string.update_no_silent_install_notice),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textPrimary
                            )
                        }
                    }

                    ManualStepRow(
                        stepNumber = "1",
                        title = "Park safely & back up settings",
                        description = "Ensure the vehicle is parked. Create a settings backup in AutoDeck Backup Centre so your layout and records are safe."
                    )
                    ManualStepRow(
                        stepNumber = "2",
                        title = "Keep the verified APK on your USB drive or Downloads",
                        description = "Open your head unit's built-in Files / File Manager app and navigate to the verified AutoDeck APK file you imported."
                    )
                    ManualStepRow(
                        stepNumber = "3",
                        title = "Approve Android's Install Unknown Apps prompt",
                        description = "If Android asks, allow installation only for your trusted Files app in system Settings. You can disable it again after updating."
                    )
                    ManualStepRow(
                        stepNumber = "4",
                        title = "Tap Update in Android Package Installer",
                        description = "Do NOT uninstall AutoDeck first—updating in place with the matching signing key keeps your settings, themes, and reminders intact."
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onDismiss(); onOpenBackupCentre() },
                                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("manual_install_open_backup_button")
                            ) {
                                Icon(AutoDeckKiaNavGlyphs.restore(), contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Backup Centre", maxLines = 1, overflow = TextOverflow.Ellipsis, color = palette.textPrimary)
                            }
                            OutlinedButton(
                                onClick = onOpenUnknownAppsSettings,
                                border = BorderStroke(1.dp, palette.borderSubtle),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("manual_install_open_settings_button")
                            ) {
                                Icon(AutoDeckKiaNavGlyphs.settings(), contentDescription = null, tint = palette.iconPrimary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Install Settings", maxLines = 1, overflow = TextOverflow.Ellipsis, color = palette.textPrimary)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onOpenAppInfo,
                                border = BorderStroke(1.dp, palette.borderSubtle),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("manual_install_open_app_info_button")
                            ) {
                                Icon(AutoDeckKiaNavGlyphs.info(), contentDescription = null, tint = palette.iconPrimary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("App Info", maxLines = 1, overflow = TextOverflow.Ellipsis, color = palette.textPrimary)
                            }
                            if (!downloadPageUrl.isNullOrBlank()) {
                                Button(
                                    onClick = { onOpenDownloadPage(downloadPageUrl) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.accent,
                                        contentColor = palette.onAccent
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("manual_install_open_release_button")
                                ) {
                                    Icon(AutoDeckKiaNavGlyphs.externalOpen(), contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Release Page", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("manual_install_dialog_close_button")
                    ) {
                        Text(stringResource(R.string.update_got_it))
                    }
                }
            }
        }
    }
}

@Composable
private fun ManualStepRow(
    stepNumber: String,
    title: String,
    description: String
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(palette.accent.copy(alpha = 0.18f))
                .border(1.dp, palette.accent.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stepNumber,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.accent
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
    }
}

/**
 * Dialog for configuring an optional official HTTPS JSON update manifest URL.
 * Rejects HTTP or URLs containing embedded credentials.
 */
@Composable
fun ConfigureUpdateEndpointDialog(
    currentUrl: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    var draft by remember(currentUrl) { mutableStateOf(currentUrl) }
    val trimmed = draft.trim()
    val isInvalid = trimmed.isNotEmpty() && UpdateManifestCodec.validateHttpsUrlStrict(trimmed) == null

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = palette.panelTop,
            border = BorderStroke(1.dp, palette.borderSubtle),
            tonalElevation = 8.dp,
            modifier = Modifier
                .padding(horizontal = 24.dp, vertical = 20.dp)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .testTag("update_endpoint_dialog")
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.update_endpoint_dialog_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
                Text(
                    text = stringResource(R.string.update_endpoint_dialog_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )

                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = { Text("HTTPS Manifest URL") },
                    placeholder = { Text("https://example.com/autodeck/update.json") },
                    singleLine = true,
                    isError = isInvalid,
                    supportingText = {
                        if (isInvalid) {
                            Text(
                                text = "Must start with https:// and contain no embedded credentials.",
                                color = palette.errorCoral
                            )
                        } else {
                            Text(
                                text = "Leave blank to operate exclusively with offline USB packages.",
                                color = palette.textSecondary
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.borderSubtle,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary,
                        cursorColor = palette.accent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("update_endpoint_url_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { draft = "" },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("update_endpoint_clear_button")
                    ) {
                        Text("Clear", color = if (currentUrl.isNotBlank() || draft.isNotBlank()) palette.errorCoral else Color.Gray)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text("Cancel", color = palette.textSecondary)
                        }
                        Button(
                            onClick = { onSave(trimmed) },
                            enabled = !isInvalid,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.onAccent
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("update_endpoint_save_button")
                        ) {
                            Text("Save")
                        }
                    }
                }
            }
        }
    }
}
