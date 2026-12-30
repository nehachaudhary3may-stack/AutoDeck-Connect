package com.example.ui.music

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.music.UsbMusicPlaybackState
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemAlbumArtPlaceholder
import com.example.ui.theme.LocalAutoDeckTheme

/**
 * Compact automotive Now Playing Mini Player integrated into the AutoDeck launcher.
 *
 * Displays album artwork, song title, artist, Play/Pause, and Next Track, adapting cleanly
 * to every AutoDeck theme (including Beige and seasonal themes). Tapping the mini player
 * opens the full native USB Music Player.
 */
@Composable
fun NowPlayingMiniPlayerBar(
    playback: UsbMusicPlaybackState,
    onOpenFullPlayer: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val track = playback.currentTrack ?: return
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val shape = RoundedCornerShape(16.dp)

    Row(
        modifier = modifier
            .height(50.dp)
            .widthIn(min = 240.dp, max = 440.dp)
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(palette.panelTop, palette.panelElevated)
                )
            )
            .border(
                BorderStroke(
                    width = 1.dp,
                    color = if (playback.isPlaying) palette.accent.copy(alpha = 0.65f) else palette.borderSubtle
                ),
                shape = shape
            )
            .padding(start = 7.dp, end = 6.dp)
            .testTag("now_playing_mini_player"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Artwork + Song Title & Artist (tap opens full USB Music Player)
        Row(
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .clip(RoundedCornerShape(11.dp))
                .clickable {
                    playUiClick()
                    onOpenFullPlayer()
                }
                .padding(horizontal = 2.dp)
                .testTag("mini_player_open_area"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .border(1.dp, palette.borderSubtle, RoundedCornerShape(9.dp))
            ) {
                AnimatedContent(
                    targetState = playback.currentArtwork,
                    transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(160)) },
                    label = "mini_player_art"
                ) { bitmap ->
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = stringResource(R.string.cd_album_art),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        OemAlbumArtPlaceholder()
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .testTag("mini_player_title")
                    )
                    if (track.isDemoTrack) {
                        Text(
                            text = stringResource(R.string.music_demo_badge),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = palette.accent,
                            maxLines = 1,
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(palette.accent.copy(alpha = 0.18f))
                                .border(1.dp, palette.accent.copy(alpha = 0.50f), RoundedCornerShape(5.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                                .testTag("mini_player_demo_badge")
                        )
                    } else {
                        val isLocal = track.origin == com.example.music.MusicSourceOrigin.INTERNAL_STORAGE ||
                            track.origin == com.example.music.MusicSourceOrigin.SINGLE_FILE
                        Text(
                            text = stringResource(
                                if (isLocal) R.string.music_mini_local_badge else R.string.music_mini_usb_badge
                            ),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = palette.accent,
                            maxLines = 1,
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(palette.accent.copy(alpha = 0.14f))
                                .border(1.dp, palette.accent.copy(alpha = 0.40f), RoundedCornerShape(5.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                                .testTag("mini_player_source_badge")
                        )
                    }
                }
                Text(
                    text = if (track.album.isNotBlank()) "${track.artist} • ${track.album}" else track.artist,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("mini_player_artist")
                )
            }
        }

        // Compact Play / Pause
        Box(
            modifier = Modifier
                .size(36.dp)
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .background(palette.accent)
                .clickable {
                    playUiClick()
                    onPlayPause()
                }
                .testTag("mini_player_play_pause"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (playback.isPlaying) AutoDeckKiaVehicleMediaGlyphs.pause() else AutoDeckKiaVehicleMediaGlyphs.play(),
                contentDescription = stringResource(R.string.cd_play_pause),
                tint = palette.onAccent,
                modifier = Modifier.size(20.dp)
            )
        }

        // Next Track
        IconButton(
            onClick = {
                playUiClick()
                onNext()
            },
            modifier = Modifier
                .size(36.dp)
                .minimumInteractiveComponentSize()
                .testTag("mini_player_next")
        ) {
            Icon(
                imageVector = AutoDeckKiaVehicleMediaGlyphs.skipNext(),
                contentDescription = stringResource(R.string.cd_next_track),
                tint = palette.iconPrimary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
