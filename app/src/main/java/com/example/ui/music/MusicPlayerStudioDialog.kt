package com.example.ui.music

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.media.MediaRepeatMode
import com.example.media.MediaUiState
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.widgets.ClockAccentChoice

/**
 * Full landscape Music Player Studio modal with live preview using the real active media session
 * (never fabricates fake song titles, artists, or artwork), all 5 designs, and full customization.
 */
@Composable
fun MusicPlayerStudioDialog(
    initialCustomization: MusicPlayerCustomization,
    liveMediaState: MediaUiState,
    onApply: (MusicPlayerCustomization) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    var draft by remember(initialCustomization) { mutableStateOf(initialCustomization.sanitized()) }
    var presetName by remember { mutableStateOf("") }

    val previewAccent = draft.accentColorChoice.toColorOrNull() ?: palette.accent
    val previewPresentation = remember(liveMediaState) {
        val hasTrack = liveMediaState.isActiveSession || liveMediaState.trackTitle.isNotBlank()
        NowPlayingDeckPresentation(
            deckMode = MusicDeckMode.LIBRARY,
            sourceKind = if (hasTrack) PlaybackSourceKind.BLUETOOTH else PlaybackSourceKind.NONE,
            sourceBadgeLabel = liveMediaState.activeAppLabel.ifBlank { "No Active Audio" },
            sourceDetailLabel = "",
            isDemoTrack = false,
            hasActiveTrack = hasTrack,
            isBluetoothDisconnected = false,
            title = liveMediaState.trackTitle.ifBlank { "No Music Playing" },
            artist = liveMediaState.artistName.ifBlank { if (hasTrack) liveMediaState.activeAppLabel else "Start playback to see live track info" },
            album = liveMediaState.albumName,
            formatTag = if (hasTrack) "LIVE" else "IDLE",
            artwork = liveMediaState.albumArt,
            isPlaying = liveMediaState.isPlaying,
            positionMs = liveMediaState.positionMs,
            durationMs = liveMediaState.durationMs,
            canSeek = hasTrack && liveMediaState.durationMs > 0L,
            shuffleEnabled = false,
            repeatMode = MediaRepeatMode.OFF,
            canFavourite = false,
            isFavourite = false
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
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 18.dp)
                .testTag("music_player_studio_dialog")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Music Player Studio",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            playUiClick()
                            draft = MusicPlayerCustomization(savedPresets = draft.savedPresets)
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("music_studio_restore_default")
                    ) {
                        Icon(AutoDeckKiaNavGlyphs.restore(), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Restore Default")
                    }
                    OutlinedButton(
                        onClick = {
                            playUiClick()
                            onDismiss()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("music_studio_cancel")
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            playUiClick()
                            onApply(draft.sanitized())
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("music_studio_apply")
                    ) {
                        Text("Apply")
                    }
                    IconButton(
                        onClick = { playUiClick(); onDismiss() },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(AutoDeckKiaNavGlyphs.close(), contentDescription = "Close", tint = palette.textSecondary)
                    }
                }

                // Body
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    // Left: Live Preview
                    val previewBg = when (draft.backgroundStyle) {
                        MusicBackgroundStyle.SOLID_DARK -> Brush.verticalGradient(listOf(Color(0xFF0A0C12), Color(0xFF10131C)))
                        MusicBackgroundStyle.GLASS -> Brush.verticalGradient(listOf(previewAccent.copy(alpha = 0.22f), palette.panelMid.copy(alpha = 0.90f)))
                        MusicBackgroundStyle.ACCENT_TINT -> Brush.verticalGradient(listOf(previewAccent.copy(alpha = 0.34f), palette.panelBottom))
                        MusicBackgroundStyle.THEME_DEFAULT -> Brush.verticalGradient(listOf(palette.panelTop, palette.panelBottom))
                    }
                    Column(
                        modifier = Modifier
                            .weight(0.42f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(18.dp))
                            .background(previewBg)
                            .border(BorderStroke(1.dp, previewAccent.copy(alpha = 0.45f)), RoundedCornerShape(18.dp))
                            .padding(14.dp)
                            .testTag("music_studio_preview"),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Live Preview • ${draft.selectedDesign.displayName}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = previewAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        MusicDesignHeroSection(
                            presentation = previewPresentation,
                            customization = draft,
                            artworkSize = 96.dp,
                            onToggleFavourite = {}
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (draft.showLyricsPreview) {
                                Text(
                                    text = "Lyrics preview unavailable for current source",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary.copy(alpha = 0.78f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (draft.progressStyle == MusicProgressStyle.LINEAR || draft.progressStyle == MusicProgressStyle.BOTH) {
                                LinearProgressIndicator(
                                    progress = { liveMediaState.progressFraction.coerceIn(0f, 1f) },
                                    color = previewAccent,
                                    trackColor = palette.sliderTrackBg,
                                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = when (draft.controlLayout) {
                                    MusicControlLayout.SPLIT -> Arrangement.SpaceBetween
                                    MusicControlLayout.COMPACT_ROW -> Arrangement.spacedBy(12.dp, Alignment.End)
                                    MusicControlLayout.CENTERED -> Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally)
                                },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(AutoDeckKiaVehicleMediaGlyphs.fastRewind(), contentDescription = null, tint = palette.iconPrimary, modifier = Modifier.size(24.dp))
                                Box(
                                    modifier = Modifier
                                        .size(if (draft.compactControls) 38.dp else 44.dp)
                                        .clip(CircleShape)
                                        .border(1.5.dp, previewAccent, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        if (liveMediaState.isPlaying) AutoDeckKiaVehicleMediaGlyphs.pause() else AutoDeckKiaVehicleMediaGlyphs.play(),
                                        contentDescription = null,
                                        tint = previewAccent,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Icon(AutoDeckKiaVehicleMediaGlyphs.fastForward(), contentDescription = null, tint = palette.iconPrimary, modifier = Modifier.size(24.dp))
                            }
                        }
                    }

                    // Right: Options
                    Column(
                        modifier = Modifier
                            .weight(0.58f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MusicStudioLabel("Player Designs (5 Styles)")
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MusicPlayerDesign.entries.forEach { design ->
                                val selected = draft.selectedDesign == design
                                Surface(
                                    onClick = { playUiClick(); draft = draft.copy(selectedDesign = design) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) palette.accentContainer else palette.panelElevated,
                                    border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) palette.accent else palette.borderSubtle),
                                    modifier = Modifier
                                        .width(154.dp)
                                        .minimumInteractiveComponentSize()
                                        .testTag("music_design_option_${design.key}")
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = design.displayName,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (selected) palette.accent else palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = design.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        MusicStudioLabel("Artwork Shape")
                        MusicStudioChipRow(
                            MusicArtworkShape.entries, draft.artworkShape, { it.label }, "music_shape_", { it.key }
                        ) { playUiClick(); draft = draft.copy(artworkShape = it) }

                        MusicStudioLabel("Background Appearance")
                        MusicStudioChipRow(
                            MusicBackgroundStyle.entries, draft.backgroundStyle, { it.label }, "music_bg_", { it.key }
                        ) { playUiClick(); draft = draft.copy(backgroundStyle = it) }

                        MusicStudioLabel("Control Arrangement")
                        MusicStudioChipRow(
                            MusicControlLayout.entries, draft.controlLayout, { it.label }, "music_controls_", { it.key }
                        ) { playUiClick(); draft = draft.copy(controlLayout = it) }

                        MusicStudioLabel("Progress Indicator")
                        MusicStudioChipRow(
                            MusicProgressStyle.entries, draft.progressStyle, { it.label }, "music_progress_", { it.key }
                        ) { playUiClick(); draft = draft.copy(progressStyle = it) }

                        MusicStudioLabel("Accent Colour")
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ClockAccentChoice.entries.forEach { choice ->
                                val selected = draft.accentColorChoice == choice
                                Surface(
                                    onClick = { playUiClick(); draft = draft.copy(accentColorChoice = choice) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) palette.accentContainer else palette.panelElevated,
                                    border = BorderStroke(1.dp, if (selected) palette.accent else palette.borderSubtle),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("music_accent_${choice.key}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(choice.toColorOrNull() ?: palette.accent)
                                        )
                                        Text(
                                            text = choice.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) palette.accent else palette.textPrimary
                                        )
                                    }
                                }
                            }
                        }

                        Text("Artwork Size: ${draft.artworkSizePercent}%", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                        Slider(
                            value = draft.artworkSizePercent.toFloat(),
                            onValueChange = { draft = draft.copy(artworkSizePercent = it.toInt()) },
                            valueRange = 75f..125f,
                            modifier = Modifier.testTag("music_artwork_size_slider")
                        )

                        Text("Animation Intensity: ${draft.animationIntensity}%", style = MaterialTheme.typography.labelLarge, color = palette.textPrimary)
                        Slider(
                            value = draft.animationIntensity.toFloat(),
                            onValueChange = { draft = draft.copy(animationIntensity = it.toInt()) },
                            valueRange = 0f..100f,
                            modifier = Modifier.testTag("music_animation_slider")
                        )

                        MusicStudioToggle("Waveform Visualization", draft.showWaveform, "music_design_waveform_switch") {
                            draft = draft.copy(showWaveform = it)
                        }
                        MusicStudioToggle("Accent Glow Halo", draft.accentGlow, "music_design_glow_switch") {
                            draft = draft.copy(accentGlow = it)
                        }
                        MusicStudioToggle("Compact Player Layout", draft.compactControls, "music_design_compact_switch") {
                            draft = draft.copy(compactControls = it)
                        }
                        MusicStudioToggle("Show Artist / Album Metadata", draft.showMetadata, "music_design_metadata_switch") {
                            draft = draft.copy(showMetadata = it)
                        }
                        MusicStudioToggle("Lyrics Preview (when available)", draft.showLyricsPreview, "music_design_lyrics_switch") {
                            draft = draft.copy(showLyricsPreview = it)
                        }

                        // Save preset row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = presetName,
                                onValueChange = { presetName = it.take(32) },
                                singleLine = true,
                                label = { Text("Save Preset") },
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = {
                                    val clean = presetName.trim()
                                    if (clean.isNotEmpty()) {
                                        val entry = MusicPlayerPreset(
                                            name = clean,
                                            design = draft.selectedDesign,
                                            showWaveform = draft.showWaveform,
                                            accentGlow = draft.accentGlow,
                                            compactControls = draft.compactControls
                                        )
                                        val merged = (listOf(entry) + draft.savedPresets.filterNot {
                                            it.name.equals(clean, ignoreCase = true)
                                        }).take(12)
                                        draft = draft.copy(savedPresets = merged)
                                        presetName = ""
                                    }
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) { Text("Save") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MusicStudioLabel(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        color = LocalAutoDeckTheme.current.textSecondary
    )
}

@Composable
private fun <T> MusicStudioChipRow(
    items: List<T>,
    selected: T,
    label: (T) -> String,
    tagPrefix: String,
    keyOf: (T) -> String,
    onSelect: (T) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { item ->
            val isSel = item == selected
            Surface(
                onClick = { onSelect(item) },
                shape = RoundedCornerShape(10.dp),
                color = if (isSel) palette.accentContainer else palette.panelElevated,
                border = BorderStroke(1.dp, if (isSel) palette.accent else palette.borderSubtle),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("$tagPrefix${keyOf(item)}")
            ) {
                Text(
                    text = label(item),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal),
                    color = if (isSel) palette.accent else palette.textPrimary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun MusicStudioToggle(label: String, checked: Boolean, testTag: String, onCheckedChange: (Boolean) -> Unit) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier.fillMaxWidth().height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
        Switch(checked = checked, onCheckedChange = onCheckedChange, modifier = Modifier.testTag(testTag))
    }
}
