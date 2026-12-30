package com.example.ui.medialibrary

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.medialibrary.MediaPlaylist
import com.example.music.UsbAudioTrack
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme

@Composable
fun PlaylistEditorDialog(
    title: String,
    initialName: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    var name by remember(initialName) { mutableStateOf(initialName) }
    val canSave = name.trim().isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        title = {
            Text(
                text = title,
                color = palette.textPrimary,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
            )
        },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 48) name = it },
                singleLine = true,
                label = { Text(stringResource(R.string.media_lib_playlist_name_label)) },
                placeholder = { Text(stringResource(R.string.media_lib_playlist_name_hint)) },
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
                    .testTag("media_lib_playlist_name_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.trim()) },
                enabled = canSave,
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("media_lib_playlist_save_button")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(stringResource(R.string.onboarding_btn_cancel), color = palette.textSecondary)
            }
        }
    )
}

@Composable
fun DeletePlaylistConfirmDialog(
    playlist: MediaPlaylist,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        title = {
            Text(
                text = stringResource(R.string.media_lib_delete_playlist_title),
                color = palette.textPrimary
            )
        },
        text = {
            Text(
                text = stringResource(R.string.media_lib_delete_playlist_body, playlist.name),
                color = palette.textSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = palette.warningAmber),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("media_lib_confirm_delete_playlist_button")
            ) {
                Text(stringResource(R.string.media_lib_delete_cta))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(stringResource(R.string.onboarding_btn_cancel), color = palette.textSecondary)
            }
        }
    )
}

@Composable
fun AddToPlaylistDialog(
    track: UsbAudioTrack,
    playlists: List<MediaPlaylist>,
    onAddToPlaylist: (playlistId: String, trackUri: String) -> Unit,
    onCreateNewWithTrack: (playlistName: String, trackUri: String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    var newName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.media_lib_add_to_playlist_title),
                    color = palette.textPrimary,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Text(
                    text = track.title,
                    color = palette.textSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (playlists.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(playlists, key = { it.id }) { pl ->
                            val alreadyAdded = track.uriString in pl.trackUris
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = palette.panelTop,
                                border = BorderStroke(1.dp, if (alreadyAdded) palette.accent else palette.borderSubtle),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clickable(enabled = !alreadyAdded) {
                                        onAddToPlaylist(pl.id, track.uriString)
                                        onDismiss()
                                    }
                                    .testTag("media_lib_pick_playlist_${pl.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = AutoDeckKiaVehicleMediaGlyphs.musicNote(filled = alreadyAdded),
                                        contentDescription = null,
                                        tint = if (alreadyAdded) palette.accent else palette.iconPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = pl.name,
                                            color = palette.textPrimary,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (alreadyAdded) {
                                                stringResource(R.string.media_lib_already_in_playlist)
                                            } else {
                                                "${pl.trackUris.size} songs"
                                            },
                                            color = if (alreadyAdded) palette.accent else palette.textSecondary,
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                    if (alreadyAdded) {
                                        Icon(
                                            imageVector = AutoDeckKiaNavGlyphs.check(),
                                            contentDescription = null,
                                            tint = palette.accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = stringResource(R.string.media_lib_no_playlists_yet_inline),
                        color = palette.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { if (it.length <= 48) newName = it },
                        singleLine = true,
                        placeholder = { Text(stringResource(R.string.media_lib_new_playlist_inline_hint)) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.accent,
                            unfocusedBorderColor = palette.borderSubtle,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("media_lib_inline_new_playlist_input")
                    )
                    OutlinedButton(
                        onClick = {
                            if (newName.isNotBlank()) {
                                onCreateNewWithTrack(newName.trim(), track.uriString)
                                onDismiss()
                            }
                        },
                        enabled = newName.trim().isNotEmpty(),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("media_lib_inline_create_playlist_button")
                    ) {
                        Icon(AutoDeckKiaNavGlyphs.add(), contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Create")
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(stringResource(R.string.doc_attachment_close), color = palette.textSecondary)
            }
        }
    )
}

@Composable
fun AddTracksToPlaylistDialog(
    playlist: MediaPlaylist,
    allTracks: List<UsbAudioTrack>,
    onConfirmAdd: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val existing = remember(playlist) { playlist.trackUris.toSet() }
    val candidates = remember(allTracks, existing) { allTracks.filterNot { it.uriString in existing } }
    val selectedUris = remember { mutableStateListOf<String>() }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        title = {
            Text(
                text = stringResource(R.string.media_lib_add_songs_to_playlist, playlist.name),
                color = palette.textPrimary,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
            )
        },
        text = {
            if (candidates.isEmpty()) {
                Text(
                    text = stringResource(R.string.media_lib_no_more_songs_to_add),
                    color = palette.textSecondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(candidates, key = { it.uriString }) { track ->
                        val checked = track.uriString in selectedUris
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    if (checked) selectedUris.remove(track.uriString)
                                    else selectedUris.add(track.uriString)
                                }
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    if (isChecked) {
                                        if (track.uriString !in selectedUris) selectedUris.add(track.uriString)
                                    } else {
                                        selectedUris.remove(track.uriString)
                                    }
                                },
                                colors = CheckboxDefaults.colors(checkedColor = palette.accent)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    color = palette.textPrimary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${track.artist} • ${track.album}",
                                    color = palette.textSecondary,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirmAdd(selectedUris.toList())
                    onDismiss()
                },
                enabled = selectedUris.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("media_lib_confirm_add_songs_button")
            ) {
                Text("Add (${selectedUris.size})")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(stringResource(R.string.onboarding_btn_cancel), color = palette.textSecondary)
            }
        }
    )
}
