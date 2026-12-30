package com.example.ui.music

import android.graphics.Bitmap
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import kotlin.math.abs
import kotlin.math.sin

/**
 * Animated harmonic waveform bar visualization used by [MusicPlayerDesign.PREMIUM_WAVEFORM]
 * and [MusicPlayerDesign.IMMERSIVE_PLAYER]. Purely driven by active playback state.
 */
@Composable
fun MusicHarmonicWaveform(
    isPlaying: Boolean,
    barCount: Int = 20,
    color: Color,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "music_waveform")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "waveform_phase"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
            .testTag("music_harmonic_waveform")
    ) {
        val w = size.width
        val h = size.height
        val count = barCount.coerceAtLeast(8)
        val gap = 4.dp.toPx()
        val barWidth = ((w - gap * (count - 1)) / count).coerceAtLeast(2f)

        for (i in 0 until count) {
            val norm = i.toFloat() / count.toFloat()
            val heightFraction = if (isPlaying) {
                val wave = 0.35f + 0.58f * abs(sin(phase + norm * 5.8f + (i % 3) * 0.45f))
                wave.coerceIn(0.18f, 0.96f)
            } else {
                (0.18f + 0.14f * abs(sin(norm * 6.0f))).coerceIn(0.16f, 0.36f)
            }
            val barHeight = h * heightFraction
            val left = i * (barWidth + gap)
            val top = (h - barHeight) / 2f
            drawRoundRect(
                color = color.copy(alpha = if (isPlaying) 0.45f + 0.5f * heightFraction else 0.32f),
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

/**
 * Hero rendering stage switching cleanly between all 5 Music Player Studio designs:
 * 1. PREMIUM_WAVEFORM
 * 2. ALBUM_FOCUS
 * 3. VIOLET_GLASS
 * 4. MINIMAL_PLAYER
 * 5. IMMERSIVE_PLAYER
 *
 * Switching designs updates UI layout ONLY—playback engine and track position stay untouched.
 */
@Composable
fun MusicDesignHeroSection(
    presentation: NowPlayingDeckPresentation,
    customization: MusicPlayerCustomization,
    artworkSize: Dp,
    onToggleFavourite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val design = customization.selectedDesign
    val customAccent = customization.accentColorChoice.toColorOrNull() ?: palette.accent
    val scaledArtwork = (artworkSize * (customization.artworkSizePercent / 100f)).coerceIn(58.dp, 196.dp)
    val artShape = when (customization.artworkShape) {
        MusicArtworkShape.CIRCLE -> androidx.compose.foundation.shape.CircleShape
        MusicArtworkShape.SQUARE -> RoundedCornerShape(4.dp)
        MusicArtworkShape.ROUNDED -> RoundedCornerShape(18.dp)
    }

    when (design) {
        MusicPlayerDesign.ALBUM_FOCUS -> {
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .testTag("music_design_album_focus"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DesignArtworkBox(
                    artwork = presentation.artwork,
                    size = (scaledArtwork * 1.12f).coerceAtMost(184.dp),
                    accentGlow = customization.accentGlow,
                    isPlaying = presentation.isPlaying,
                    cornerRadius = 22.dp,
                    accentOverride = customAccent,
                    shapeOverride = artShape
                )
                Text(
                    text = presentation.title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("usb_now_playing_title")
                )
                Text(
                    text = presentation.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("usb_now_playing_artist")
                )
                if (presentation.album.isNotBlank() || presentation.formatTag.isNotBlank()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (presentation.album.isNotBlank()) {
                            Text(
                                text = presentation.album,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("usb_now_playing_album")
                            )
                        }
                        if (presentation.formatTag.isNotBlank()) {
                            Surface(
                                color = palette.accent.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = presentation.formatTag,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = palette.accent,
                                    maxLines = 1,
                                    modifier = Modifier
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                        .testTag("usb_now_playing_format_badge")
                                )
                            }
                        }
                    }
                }
                if (customization.showWaveform) {
                    MusicHarmonicWaveform(
                        isPlaying = presentation.isPlaying,
                        barCount = 16,
                        color = palette.accent,
                        modifier = Modifier.fillMaxWidth(0.68f).height(18.dp)
                    )
                }
            }
        }

        MusicPlayerDesign.VIOLET_GLASS -> {
            Surface(
                color = palette.accent.copy(alpha = if (customization.accentGlow) 0.14f else 0.08f),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.2.dp, palette.accent.copy(alpha = 0.45f)),
                modifier = modifier
                    .fillMaxWidth()
                    .testTag("music_design_violet_glass")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    palette.accent.copy(alpha = 0.22f),
                                    Color.Transparent,
                                    palette.panelElevated.copy(alpha = 0.30f)
                                )
                            )
                        )
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    DesignArtworkBox(
                        artwork = presentation.artwork,
                        size = artworkSize.coerceIn(82.dp, 124.dp),
                        accentGlow = true,
                        isPlaying = presentation.isPlaying,
                        cornerRadius = 16.dp
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        DesignMetaHeader(presentation, onToggleFavourite)
                        if (customization.showWaveform) {
                            Spacer(modifier = Modifier.height(4.dp))
                            MusicHarmonicWaveform(
                                isPlaying = presentation.isPlaying,
                                barCount = 18,
                                color = palette.accent,
                                modifier = Modifier.height(22.dp)
                            )
                        }
                    }
                }
            }
        }

        MusicPlayerDesign.MINIMAL_PLAYER -> {
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .testTag("music_design_minimal_player"),
                horizontalAlignment = Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = presentation.sourceBadgeLabel.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.accent,
                    maxLines = 1
                )
                Text(
                    text = presentation.title,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("usb_now_playing_title")
                )
                Text(
                    text = presentation.artist,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("usb_now_playing_artist")
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (presentation.album.isNotBlank()) {
                        Text(
                            text = presentation.album,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("usb_now_playing_album")
                        )
                    }
                    if (presentation.formatTag.isNotBlank()) {
                        Surface(
                            color = palette.accent.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = presentation.formatTag,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = palette.accent,
                                maxLines = 1,
                                modifier = Modifier
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .testTag("usb_now_playing_format_badge")
                            )
                        }
                    }
                }
            }
        }

        MusicPlayerDesign.IMMERSIVE_PLAYER -> {
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                palette.accent.copy(alpha = if (customization.accentGlow) 0.34f else 0.16f),
                                palette.panelElevated.copy(alpha = 0.85f),
                                palette.panelBottom
                            )
                        )
                    )
                    .border(BorderStroke(1.dp, palette.accent.copy(alpha = 0.42f)), RoundedCornerShape(20.dp))
                    .padding(14.dp)
                    .testTag("music_design_immersive_player")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        DesignArtworkBox(
                            artwork = presentation.artwork,
                            size = artworkSize.coerceIn(78.dp, 128.dp),
                            accentGlow = customization.accentGlow,
                            isPlaying = presentation.isPlaying,
                            cornerRadius = 18.dp
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            DesignMetaHeader(presentation, onToggleFavourite)
                        }
                    }
                    if (customization.showWaveform) {
                        MusicHarmonicWaveform(
                            isPlaying = presentation.isPlaying,
                            barCount = 26,
                            color = palette.accent,
                            modifier = Modifier.height(26.dp)
                        )
                    }
                }
            }
        }

        MusicPlayerDesign.PREMIUM_WAVEFORM -> {
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .testTag("music_design_premium_waveform"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    DesignArtworkBox(
                        artwork = presentation.artwork,
                        size = artworkSize.coerceIn(82.dp, 134.dp),
                        accentGlow = customization.accentGlow,
                        isPlaying = presentation.isPlaying,
                        cornerRadius = 16.dp
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        DesignMetaHeader(presentation, onToggleFavourite)
                    }
                }
                if (customization.showWaveform) {
                    MusicHarmonicWaveform(
                        isPlaying = presentation.isPlaying,
                        barCount = 24,
                        color = palette.accent,
                        modifier = Modifier.height(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DesignArtworkBox(
    artwork: Bitmap?,
    size: Dp,
    accentGlow: Boolean,
    isPlaying: Boolean,
    cornerRadius: Dp,
    accentOverride: Color? = null,
    shapeOverride: androidx.compose.ui.graphics.Shape? = null
) {
    val palette = LocalAutoDeckTheme.current
    val effectiveAccent = accentOverride ?: palette.accent
    val shape = shapeOverride ?: RoundedCornerShape(cornerRadius)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        palette.panelElevated,
                        effectiveAccent.copy(alpha = if (accentGlow && isPlaying) 0.28f else 0.12f)
                    )
                )
            )
            .border(
                BorderStroke(
                    width = if (accentGlow && isPlaying) 1.6.dp else 1.dp,
                    color = if (accentGlow && isPlaying) effectiveAccent.copy(alpha = 0.7f) else palette.borderSubtle
                ),
                shape
            )
            .testTag("usb_now_playing_artwork"),
        contentAlignment = Alignment.Center
    ) {
        if (artwork != null) {
            Image(
                bitmap = artwork.asImageBitmap(),
                contentDescription = stringResource(R.string.cd_album_art),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = AutoDeckKiaVehicleMediaGlyphs.musicNote(filled = true),
                contentDescription = stringResource(R.string.cd_album_art),
                tint = palette.accent.copy(alpha = 0.85f),
                modifier = Modifier.size((size * 0.42f).coerceIn(28.dp, 56.dp))
            )
        }
    }
}

@Composable
private fun DesignMetaHeader(
    presentation: NowPlayingDeckPresentation,
    onToggleFavourite: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = presentation.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("usb_now_playing_title")
            )
            Text(
                text = presentation.artist,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("usb_now_playing_artist")
            )
            if (presentation.album.isNotBlank() || presentation.formatTag.isNotBlank()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (presentation.album.isNotBlank()) {
                        Text(
                            text = presentation.album,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .testTag("usb_now_playing_album")
                        )
                    }
                    if (presentation.formatTag.isNotBlank()) {
                        Surface(
                            color = palette.accent.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = presentation.formatTag,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = palette.accent,
                                maxLines = 1,
                                modifier = Modifier
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .testTag("usb_now_playing_format_badge")
                            )
                        }
                    }
                }
            }
        }
        if (presentation.canFavourite) {
            Surface(
                onClick = onToggleFavourite,
                shape = RoundedCornerShape(12.dp),
                color = if (presentation.isFavourite) palette.accentContainer else Color.Transparent,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("usb_music_fav_button_design")
            ) {
                Box(modifier = Modifier.padding(10.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.star(filled = presentation.isFavourite),
                        contentDescription = stringResource(R.string.music_cd_favourite),
                        tint = if (presentation.isFavourite) palette.accent else palette.textSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

/**
 * Dialog letting users choose any of the 5 Music Player Studio designs, toggle waveform/glow/compact
 * options, and save/apply custom presets — all persisted safely offline.
 */
@Composable
fun MusicPlayerDesignPickerDialog(
    customization: MusicPlayerCustomization,
    onUpdateCustomization: (MusicPlayerCustomization) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    var presetName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        title = {
            Text(
                text = stringResource(R.string.music_design_picker_title),
                color = palette.textPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MusicPlayerDesign.entries.forEach { design ->
                    val selected = customization.selectedDesign == design
                    Surface(
                        color = if (selected) palette.accentContainer else palette.panelElevated,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (selected) palette.accent else palette.borderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                playUiClick()
                                onUpdateCustomization(customization.copy(selectedDesign = design))
                            }
                            .testTag("music_design_option_${design.key}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = design.displayName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (selected) palette.accent else palette.textPrimary
                                )
                                Text(
                                    text = design.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = AutoDeckKiaNavGlyphs.checkCircle(filled = true),
                                    contentDescription = "Selected",
                                    tint = palette.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.music_design_waveform_toggle), color = palette.textPrimary)
                    Switch(
                        checked = customization.showWaveform,
                        onCheckedChange = {
                            onUpdateCustomization(customization.copy(showWaveform = it))
                        },
                        modifier = Modifier.testTag("music_design_waveform_switch")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.music_design_glow_toggle), color = palette.textPrimary)
                    Switch(
                        checked = customization.accentGlow,
                        onCheckedChange = {
                            onUpdateCustomization(customization.copy(accentGlow = it))
                        },
                        modifier = Modifier.testTag("music_design_glow_switch")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.music_design_compact_toggle), color = palette.textPrimary)
                    Switch(
                        checked = customization.compactControls,
                        onCheckedChange = {
                            onUpdateCustomization(customization.copy(compactControls = it))
                        },
                        modifier = Modifier.testTag("music_design_compact_switch")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = presetName,
                        onValueChange = { presetName = it.take(32) },
                        singleLine = true,
                        label = { Text("Preset name") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            val cleanName = presetName.trim()
                            if (cleanName.isNotEmpty()) {
                                val next = MusicPlayerPreset(
                                    name = cleanName,
                                    design = customization.selectedDesign,
                                    showWaveform = customization.showWaveform,
                                    accentGlow = customization.accentGlow,
                                    compactControls = customization.compactControls
                                )
                                val merged = (listOf(next) + customization.savedPresets.filterNot {
                                    it.name.equals(cleanName, ignoreCase = true)
                                }).take(12)
                                onUpdateCustomization(customization.copy(savedPresets = merged))
                                presetName = ""
                            }
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text(stringResource(R.string.widgets_done_editing))
                    }
                }

                if (customization.savedPresets.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        customization.savedPresets.take(3).forEach { preset ->
                            Surface(
                                onClick = {
                                    playUiClick()
                                    onUpdateCustomization(
                                        customization.copy(
                                            selectedDesign = preset.design,
                                            showWaveform = preset.showWaveform,
                                            accentGlow = preset.accentGlow,
                                            compactControls = preset.compactControls
                                        )
                                    )
                                },
                                shape = RoundedCornerShape(50),
                                color = palette.panelElevated,
                                border = BorderStroke(1.dp, palette.borderSubtle),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text(
                                    text = preset.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent)
            ) {
                Text(stringResource(R.string.widgets_done_editing))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cd_close), color = palette.textSecondary)
            }
        }
    )
}
