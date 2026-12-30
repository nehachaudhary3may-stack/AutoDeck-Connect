package com.example.ui.music

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemAlbumArtPlaceholder
import com.example.ui.theme.LocalAutoDeckTheme

/**
 * Top OEM Playback Source Indicator bar inside the Now Playing console.
 * Clearly shows the active audio source (USB, Local Storage, Bluetooth, Android Auto,
 * Apple CarPlay, or Demo Mode) alongside a 1-tap Bluetooth/Library deck switcher.
 */
@Composable
fun PlaybackSourceIndicatorBar(
    presentation: NowPlayingDeckPresentation,
    onToggleDeckMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    val sourceColor = when (presentation.sourceKind) {
        PlaybackSourceKind.USB -> palette.accent
        PlaybackSourceKind.LOCAL -> Color(0xFF4CD97B)
        PlaybackSourceKind.BLUETOOTH -> Color(0xFF4CD97B)
        PlaybackSourceKind.ANDROID_AUTO,
        PlaybackSourceKind.APPLE_CARPLAY -> palette.accent
        PlaybackSourceKind.DEMO -> Color(0xFFF59E0B)
        PlaybackSourceKind.NONE -> palette.textSecondary
    }
    val sourceIcon = when (presentation.sourceKind) {
        PlaybackSourceKind.USB -> AutoDeckKiaVehicleMediaGlyphs.usb()
        PlaybackSourceKind.LOCAL -> AutoDeckKiaVehicleMediaGlyphs.storage()
        PlaybackSourceKind.BLUETOOTH -> AutoDeckKiaVehicleMediaGlyphs.bluetooth(connected = true)
        PlaybackSourceKind.ANDROID_AUTO -> AutoDeckKiaVehicleMediaGlyphs.car(filled = true)
        PlaybackSourceKind.APPLE_CARPLAY -> AutoDeckKiaVehicleMediaGlyphs.smartphone(filled = true)
        PlaybackSourceKind.DEMO,
        PlaybackSourceKind.NONE -> AutoDeckKiaVehicleMediaGlyphs.musicNote()
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("usb_now_playing_source_bar"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(sourceColor.copy(alpha = 0.13f))
                .border(1.dp, sourceColor.copy(alpha = 0.42f), RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (presentation.isDemoTrack) {
                Text(
                    text = stringResource(R.string.music_demo_badge),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.onAccent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(palette.accent)
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                        .testTag("usb_now_playing_demo_badge")
                )
            } else {
                Icon(
                    imageVector = sourceIcon,
                    contentDescription = null,
                    tint = sourceColor,
                    modifier = Modifier.size(15.dp)
                )
            }

            val fullLabel = if (presentation.sourceDetailLabel.isNotBlank() &&
                !presentation.sourceDetailLabel.equals(presentation.sourceBadgeLabel, ignoreCase = true)
            ) {
                "${presentation.sourceBadgeLabel} • ${presentation.sourceDetailLabel}"
            } else {
                presentation.sourceBadgeLabel
            }

            Text(
                text = fullLabel,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (presentation.sourceKind == PlaybackSourceKind.NONE) {
                    palette.textSecondary
                } else {
                    palette.textPrimary
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .testTag("usb_now_playing_source_indicator")
            )

            if (presentation.isPlaying) {
                MiniLiveVisualizerBars(color = sourceColor)
            }
        }

        // Quick 1-tap Deck Source Toggle (Bluetooth <-> USB / Local)
        val isBtMode = presentation.deckMode == MusicDeckMode.BLUETOOTH
        Row(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .height(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (isBtMode) palette.accentContainer else palette.buttonSurface.copy(alpha = 0.85f))
                .border(
                    width = 1.dp,
                    color = if (isBtMode) palette.accent else palette.borderSubtle,
                    shape = RoundedCornerShape(10.dp)
                )
                .clickable {
                    playUiClick()
                    onToggleDeckMode()
                }
                .padding(horizontal = 10.dp)
                .testTag("usb_music_bt_deck_toggle"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = if (isBtMode) AutoDeckKiaVehicleMediaGlyphs.musicNote() else AutoDeckKiaVehicleMediaGlyphs.bluetooth(connected = true),
                contentDescription = null,
                tint = if (isBtMode) palette.accent else palette.iconPrimary,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = if (isBtMode) {
                    stringResource(R.string.music_library_deck_switch)
                } else {
                    stringResource(R.string.music_bt_deck_switch)
                },
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (isBtMode) palette.accent else palette.textPrimary,
                maxLines = 1
            )
        }
    }
}

/**
 * Centered OEM Hero Album Artwork Stage with ambient glow halo and optional subtle vinyl edge.
 */
@Composable
fun MusicPlayerArtworkStage(
    artwork: Bitmap?,
    artworkSize: Dp,
    isPlaying: Boolean,
    hasActiveTrack: Boolean,
    showVinylAccent: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val infiniteTransition = rememberInfiniteTransition(label = "oem_art_halo")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "oem_halo_pulse"
    )
    val glowScale = if (isPlaying) pulse else 0.92f
    val glowAlpha = if (isPlaying) 0.30f else if (hasActiveTrack) 0.14f else 0.07f

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        // Ambient Canvas radial glow behind artwork
        Canvas(
            modifier = Modifier.size(artworkSize * 1.38f)
        ) {
            val radius = (size.minDimension / 2f) * glowScale
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.accent.copy(alpha = glowAlpha),
                        palette.accent.copy(alpha = glowAlpha * 0.35f),
                        Color.Transparent
                    ),
                    center = Offset(size.width / 2f, size.height / 2f),
                    radius = radius
                ),
                radius = radius
            )
        }

        // Subtle vinyl disc peek on wider head-unit layouts when a track is loaded
        if (showVinylAccent && hasActiveTrack) {
            val discSize = artworkSize * 0.86f
            Canvas(
                modifier = Modifier
                    .offset(x = artworkSize * 0.24f)
                    .size(discSize)
            ) {
                val r = size.minDimension / 2f
                drawCircle(
                    color = Color(0xFF14161D),
                    radius = r
                )
                drawCircle(
                    color = palette.borderSubtle.copy(alpha = 0.55f),
                    radius = r * 0.88f,
                    style = Stroke(width = 1.2f)
                )
                drawCircle(
                    color = palette.borderSubtle.copy(alpha = 0.35f),
                    radius = r * 0.68f,
                    style = Stroke(width = 1f)
                )
                drawCircle(
                    color = palette.accent.copy(alpha = if (isPlaying) 0.85f else 0.45f),
                    radius = r * 0.28f
                )
                drawCircle(
                    color = Color(0xFF0E1015),
                    radius = r * 0.08f
                )
            }
        }

        // Framed Hero Album Art Sleeve
        val artCorner = (artworkSize * 0.13f).coerceIn(12.dp, 22.dp)
        Box(
            modifier = Modifier
                .then(
                    if (showVinylAccent && hasActiveTrack) {
                        Modifier.offset(x = -artworkSize * 0.09f)
                    } else {
                        Modifier
                    }
                )
                .size(artworkSize)
                .clip(RoundedCornerShape(artCorner))
                .background(palette.panelElevated)
                .border(
                    width = if (isPlaying) 1.5.dp else 1.dp,
                    color = if (isPlaying) palette.accent.copy(alpha = 0.62f) else palette.borderSubtle,
                    shape = RoundedCornerShape(artCorner)
                )
                .testTag("usb_now_playing_artwork")
        ) {
            AnimatedContent(
                targetState = artwork,
                transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(180)) },
                label = "oem_hero_artwork"
            ) { bitmap ->
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = stringResource(R.string.cd_album_art),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    OemAlbumArtPlaceholder(modifier = Modifier.fillMaxSize())
                }
            }
        }
    }
}

/**
 * Honest disconnected Bluetooth deck card shown when the driver switches the player
 * to Bluetooth mode with no phone or CarPlay/Android Auto session connected.
 */
@Composable
fun BluetoothDisconnectedHeroCard(
    onOpenBluetoothSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.panelElevated.copy(alpha = 0.78f))
            .border(1.dp, palette.borderSubtle, RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("usb_music_bt_disconnected_card"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(palette.accent.copy(alpha = 0.14f))
                .border(1.dp, palette.accent.copy(alpha = 0.42f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = AutoDeckKiaVehicleMediaGlyphs.bluetooth(connected = false),
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(22.dp)
            )
        }
        Text(
            text = stringResource(R.string.music_bt_disconnected_title),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = palette.textPrimary,
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(R.string.music_bt_disconnected_hint),
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        OutlinedButton(
            onClick = {
                playUiClick()
                onOpenBluetoothSettings()
            },
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.accent),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("usb_music_open_bt_settings_button")
        ) {
            Icon(
                imageVector = AutoDeckKiaVehicleMediaGlyphs.bluetooth(connected = false),
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.music_bt_open_settings),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
            )
        }
    }
}

@Composable
private fun MiniLiveVisualizerBars(color: Color) {
    val transition = rememberInfiniteTransition(label = "mini_eq_bars")
    val bar1 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(420), RepeatMode.Reverse),
        label = "eq1"
    )
    val bar2 by transition.animateFloat(
        initialValue = 0.95f,
        targetValue = 0.30f,
        animationSpec = infiniteRepeatable(tween(520), RepeatMode.Reverse),
        label = "eq2"
    )
    val bar3 by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.90f,
        animationSpec = infiniteRepeatable(tween(380), RepeatMode.Reverse),
        label = "eq3"
    )
    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.height(12.dp)
    ) {
        listOf(bar1, bar2, bar3).forEach { level ->
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height((12f * level).dp)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(color)
            )
        }
    }
}
