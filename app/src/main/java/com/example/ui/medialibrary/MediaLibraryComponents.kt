package com.example.ui.medialibrary

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.medialibrary.MediaLibraryUiState
import com.example.medialibrary.MediaPlaylist
import com.example.medialibrary.UnifiedMediaFolder
import com.example.music.MusicAlbumGroup
import com.example.music.MusicArtistGroup
import com.example.music.MusicSourceOrigin
import com.example.music.UsbAudioTrack
import com.example.music.UsbMusicStore
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.video.VideoLibraryItem
import com.example.video.VideoResumeStore
import com.example.video.VideoSourceOrigin

@Composable
fun MediaLibrarySummaryStrip(
    state: MediaLibraryUiState,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SummaryStatPill(label = "${state.audioTracks.size} Songs", testTag = "media_lib_stat_songs")
        SummaryStatPill(label = "${state.videos.size} Videos", testTag = "media_lib_stat_videos")
        SummaryStatPill(label = "${state.artists.size} Artists")
        SummaryStatPill(label = "${state.albums.size} Albums")
        SummaryStatPill(label = "${state.folders.size} Folders")
        SummaryStatPill(label = "${state.playlists.size} Playlists")
        if (state.duplicatesRemoved > 0) {
            SummaryStatPill(
                label = "${state.duplicatesRemoved} Dupes Skipped",
                highlighted = true,
                testTag = "media_lib_stat_dupes"
            )
        }
        SummaryStatPill(
            label = if (state.removableUsbMountedCount > 0 || state.availableUsbRootsCount > 0) {
                "USB Connected"
            } else {
                "Offline Local"
            },
            highlighted = state.removableUsbMountedCount > 0 || state.availableUsbRootsCount > 0
        )
    }
}

@Composable
private fun SummaryStatPill(
    label: String,
    highlighted: Boolean = false,
    testTag: String? = null
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (highlighted) palette.accentContainer else palette.panelMid,
        border = BorderStroke(1.dp, if (highlighted) palette.accent.copy(alpha = 0.65f) else palette.borderSubtle),
        modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier
    ) {
        Text(
            text = label,
            color = if (highlighted) palette.accent else palette.textSecondary,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            maxLines = 1
        )
    }
}

@Composable
fun MediaSongRowCard(
    track: UsbAudioTrack,
    isFavourite: Boolean,
    onPlay: () -> Unit,
    onToggleFavourite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    showReorderControls: Boolean = false,
    canMoveUp: Boolean = false,
    canMoveDown: Boolean = false,
    onMoveUp: () -> Unit = {},
    onMoveDown: () -> Unit = {},
    onRemoveFromPlaylist: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val isUsb = track.origin == MusicSourceOrigin.USB_DRIVE

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onPlay)
            .testTag("media_lib_song_${track.title}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isUsb) palette.accentContainer else palette.panelTop),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isUsb) AutoDeckKiaVehicleMediaGlyphs.usb() else AutoDeckKiaVehicleMediaGlyphs.musicNote(filled = true),
                    contentDescription = null,
                    tint = if (isUsb) palette.accent else palette.iconPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = track.title,
                    color = palette.textPrimary,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append(track.artist)
                        if (track.album.isNotBlank()) {
                            append(" • ")
                            append(track.album)
                        }
                    },
                    color = palette.textSecondary,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (isUsb) "USB" else "Local",
                        color = if (isUsb) palette.accent else palette.textSecondary,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium)
                    )
                    if (track.durationMs > 0L) {
                        Text(
                            text = UsbMusicStore.formatDuration(track.durationMs),
                            color = palette.textSecondary,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    if (track.sizeBytes > 0L) {
                        Text(
                            text = VideoResumeStore.formatFileSize(track.sizeBytes),
                            color = palette.textSecondary,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            if (showReorderControls) {
                IconButton(
                    onClick = onMoveUp,
                    enabled = canMoveUp,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.chevronUp(),
                        contentDescription = stringResource(R.string.media_lib_move_up),
                        tint = if (canMoveUp) palette.iconPrimary else palette.textSecondary.copy(alpha = 0.3f),
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onMoveDown,
                    enabled = canMoveDown,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.chevronDown(),
                        contentDescription = stringResource(R.string.media_lib_move_down),
                        tint = if (canMoveDown) palette.iconPrimary else palette.textSecondary.copy(alpha = 0.3f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                IconButton(
                    onClick = onToggleFavourite,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("media_lib_fav_${track.title}")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.star(filled = isFavourite),
                        contentDescription = stringResource(R.string.media_lib_toggle_favourite),
                        tint = if (isFavourite) palette.accent else palette.iconSubtle,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onAddToPlaylist,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("media_lib_add_pl_${track.title}")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.add(),
                        contentDescription = stringResource(R.string.media_lib_add_to_playlist_title),
                        tint = palette.iconPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (onRemoveFromPlaylist != null) {
                IconButton(
                    onClick = onRemoveFromPlaylist,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("media_lib_remove_from_pl_${track.title}")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.close(),
                        contentDescription = stringResource(R.string.media_lib_remove_from_playlist),
                        tint = palette.warningAmber,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun MediaVideoRowCard(
    video: VideoLibraryItem,
    onPlayVideo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val isUsb = video.origin == VideoSourceOrigin.USB_DRIVE

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onPlayVideo)
            .testTag("media_lib_video_${video.displayName}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(width = 56.dp, height = 42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isUsb) palette.accentContainer else palette.panelTop),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.video(filled = true),
                    contentDescription = null,
                    tint = if (isUsb) palette.accent else palette.iconPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = video.displayName,
                    color = palette.textPrimary,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${if (isUsb) "USB" else "Local"} • ${video.folderName}",
                        color = if (isUsb) palette.accent else palette.textSecondary,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (video.durationMs > 0L) {
                        Text(
                            text = VideoResumeStore.formatVideoDuration(video.durationMs),
                            color = palette.textSecondary,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    if (video.sizeBytes > 0L) {
                        Text(
                            text = VideoResumeStore.formatFileSize(video.sizeBytes),
                            color = palette.textSecondary,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
                if (video.resumePositionMs > 3_000L) {
                    Text(
                        text = "Resume at ${VideoResumeStore.formatVideoDuration(video.resumePositionMs)}",
                        color = palette.accent,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium)
                    )
                }
            }

            Icon(
                imageVector = AutoDeckKiaVehicleMediaGlyphs.play(filled = true),
                contentDescription = stringResource(R.string.media_lib_play_video),
                tint = palette.accent,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
fun MediaArtistCard(
    artist: MusicArtistGroup,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("media_lib_artist_${artist.artistName}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = AutoDeckKiaNavGlyphs.person(filled = true),
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(24.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = artist.artistName,
                    color = palette.textPrimary,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${artist.trackCount} songs • ${artist.albumCount} albums",
                    color = palette.textSecondary,
                    style = MaterialTheme.typography.labelSmall
                )
            }
            Icon(AutoDeckKiaNavGlyphs.chevronRight(), contentDescription = null, tint = palette.iconSubtle)
        }
    }
}

@Composable
fun MediaAlbumCard(
    album: MusicAlbumGroup,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("media_lib_album_${album.albumName}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = AutoDeckKiaVehicleMediaGlyphs.disc(filled = true),
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(24.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = album.albumName,
                    color = palette.textPrimary,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${album.artistName} • ${album.trackCount} songs",
                    color = palette.textSecondary,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(AutoDeckKiaNavGlyphs.chevronRight(), contentDescription = null, tint = palette.iconSubtle)
        }
    }
}

@Composable
fun MediaFolderCard(
    folder: UnifiedMediaFolder,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("media_lib_folder_${folder.displayName}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = if (folder.isUsb) AutoDeckKiaVehicleMediaGlyphs.usb() else AutoDeckKiaVehicleMediaGlyphs.folder(filled = true),
                contentDescription = null,
                tint = if (folder.isUsb) palette.accent else palette.iconPrimary,
                modifier = Modifier.size(24.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = folder.displayName,
                    color = palette.textPrimary,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append(if (folder.isUsb) "USB" else "Local")
                        if (folder.audioCount > 0) append(" • ${folder.audioCount} songs")
                        if (folder.videoCount > 0) append(" • ${folder.videoCount} videos")
                    },
                    color = palette.textSecondary,
                    style = MaterialTheme.typography.labelSmall
                )
            }
            Icon(AutoDeckKiaNavGlyphs.chevronRight(), contentDescription = null, tint = palette.iconSubtle)
        }
    }
}

@Composable
fun MediaPlaylistCard(
    playlist: MediaPlaylist,
    availableCount: Int,
    missingCount: Int,
    onOpen: () -> Unit,
    onPlayAll: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .testTag("media_lib_playlist_card_${playlist.name}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.accentContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.layers(filled = true),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.name,
                    color = palette.textPrimary,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append("$availableCount playable")
                        if (missingCount > 0) append(" • $missingCount offline/missing")
                    },
                    color = if (missingCount > 0) palette.warningAmber else palette.textSecondary,
                    style = MaterialTheme.typography.labelSmall
                )
            }
            IconButton(
                onClick = onPlayAll,
                enabled = availableCount > 0,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("media_lib_play_playlist_${playlist.name}")
            ) {
                Icon(
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.play(filled = true),
                    contentDescription = stringResource(R.string.media_lib_play_playlist),
                    tint = if (availableCount > 0) palette.accent else palette.textSecondary.copy(alpha = 0.35f)
                )
            }
            IconButton(
                onClick = onRename,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("media_lib_rename_playlist_${playlist.name}")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.edit(),
                    contentDescription = stringResource(R.string.media_lib_rename_playlist),
                    tint = palette.iconPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("media_lib_delete_playlist_${playlist.name}")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.delete(),
                    contentDescription = stringResource(R.string.media_lib_delete_cta),
                    tint = palette.warningAmber,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun MediaLibraryEmptyCard(
    title: String,
    description: String,
    onAddFolder: () -> Unit,
    onScanNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .testTag("media_lib_empty_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = AutoDeckKiaVehicleMediaGlyphs.folder(filled = true),
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(38.dp)
            )
            Text(
                text = title,
                color = palette.textPrimary,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                textAlign = TextAlign.Center
            )
            Text(
                text = description,
                color = palette.textSecondary,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onAddFolder,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("media_lib_empty_add_folder_button")
                ) {
                    Icon(AutoDeckKiaVehicleMediaGlyphs.usb(), contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.media_lib_add_folder_usb))
                }
                OutlinedButton(
                    onClick = onScanNow,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(AutoDeckKiaNavGlyphs.refresh(), contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.media_lib_rescan_cta))
                }
            }
        }
    }
}
