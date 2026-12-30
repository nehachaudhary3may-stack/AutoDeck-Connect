package com.example.ui.equalizer

import androidx.compose.foundation.BorderStroke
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
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.AudioHardwareCapabilities
import com.example.audio.AudioPlaybackSource
import com.example.audio.AudioSourceRoutingEntry
import com.example.audio.PlaybackSourceClassifier
import com.example.audio.SourceRoutingSupport
import com.example.system.LocalUiSoundFeedback
import com.example.ui.theme.LocalAutoDeckTheme

/**
 * Compact horizontal Sound Studio 2.0 playback-source routing bar showing real support
 * and active stream routing across USB, Local Music, Bluetooth, Android Auto, and Apple CarPlay.
 */
@Composable
fun SoundStudioSourcesStrip(
    activeSource: AudioPlaybackSource,
    entries: List<AudioSourceRoutingEntry>,
    capabilities: AudioHardwareCapabilities,
    onInspectSources: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    val resolvedEntries = remember(entries, activeSource, capabilities) {
        entries.ifEmpty {
            PlaybackSourceClassifier.classifySources(
                activePackage = "",
                selfPackage = "",
                isNativeMusicPlaying = false,
                nativeMusicOrigin = null,
                isBluetoothAudioConnected = false,
                capabilities = capabilities,
                conflictReason = com.example.audio.AudioConflictReason.NONE,
                hasExternalSession = false
            ).second
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .testTag("eq_playback_source_card"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.eq_sources_title),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = palette.textSecondary,
            maxLines = 1
        )

        resolvedEntries.forEach { entry ->
            val isActive = entry.isActive || entry.source == activeSource
            val isBypassed = entry.support == SourceRoutingSupport.PROJECTION_BYPASSED
            val isUnavailable = entry.support == SourceRoutingSupport.HARDWARE_UNAVAILABLE

            Surface(
                onClick = {
                    playUiClick()
                    onInspectSources()
                },
                shape = RoundedCornerShape(10.dp),
                color = when {
                    isActive && isBypassed -> palette.warningAmber.copy(alpha = 0.16f)
                    isActive -> palette.accentContainer
                    else -> palette.panelElevated.copy(alpha = 0.72f)
                },
                border = BorderStroke(
                    width = if (isActive) 1.3.dp else 1.dp,
                    color = when {
                        isActive && isBypassed -> palette.warningAmber
                        isActive -> palette.accent
                        else -> palette.borderSubtle
                    }
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("eq_source_chip_${entry.source.key}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = iconForPlaybackSource(entry.source),
                        contentDescription = null,
                        tint = when {
                            isActive && isBypassed -> palette.warningAmber
                            isActive -> palette.accent
                            isUnavailable -> palette.textSecondary.copy(alpha = 0.65f)
                            else -> palette.iconPrimary
                        },
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = entry.source.shortLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = when {
                            isActive -> palette.textPrimary
                            isUnavailable -> palette.textSecondary.copy(alpha = 0.75f)
                            else -> palette.textSecondary
                        },
                        maxLines = 1
                    )
                    if (isActive) {
                        Text(
                            text = if (isBypassed) {
                                stringResource(R.string.eq_source_badge_bypassed)
                            } else {
                                stringResource(R.string.eq_source_badge_active)
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (isBypassed) palette.warningAmber else palette.accent,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Surface(
            onClick = {
                playUiClick()
                onInspectSources()
            },
            shape = RoundedCornerShape(10.dp),
            color = palette.buttonSurface,
            border = BorderStroke(1.dp, palette.borderSubtle),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("eq_source_routing_info_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.info(),
                    contentDescription = stringResource(R.string.cd_eq_source_routing_info),
                    tint = palette.accent,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.eq_source_routing_cta),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textPrimary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun SoundStudioSourceRoutingDialog(
    entries: List<AudioSourceRoutingEntry>,
    activeSource: AudioPlaybackSource,
    capabilities: AudioHardwareCapabilities,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val resolvedEntries = remember(entries, activeSource, capabilities) {
        entries.ifEmpty {
            PlaybackSourceClassifier.classifySources(
                activePackage = "",
                selfPackage = "",
                isNativeMusicPlaying = false,
                nativeMusicOrigin = null,
                isBluetoothAudioConnected = false,
                capabilities = capabilities,
                conflictReason = com.example.audio.AudioConflictReason.NONE,
                hasExternalSession = false
            ).second
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelElevated,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        title = {
            Text(
                text = stringResource(R.string.eq_source_dialog_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                resolvedEntries.forEach { entry ->
                    val isActive = entry.isActive || entry.source == activeSource
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isActive) palette.accentContainer else palette.panelMid,
                        border = BorderStroke(
                            1.dp,
                            if (isActive) palette.accent else palette.borderSubtle
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = iconForPlaybackSource(entry.source),
                                        contentDescription = null,
                                        tint = if (isActive) palette.accent else palette.iconPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = entry.source.displayName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = palette.textPrimary
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = palette.buttonSurface,
                                    border = BorderStroke(1.dp, palette.borderSubtle)
                                ) {
                                    Text(
                                        text = entry.support.badgeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.accent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Text(
                                text = entry.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("eq_source_dialog_close")
            ) {
                Text(text = stringResource(R.string.doc_attachment_close), color = palette.accent)
            }
        }
    )
}

private fun iconForPlaybackSource(source: AudioPlaybackSource): ImageVector = when (source) {
    AudioPlaybackSource.USB_AUDIO -> AutoDeckKiaVehicleMediaGlyphs.usb()
    AudioPlaybackSource.LOCAL_MUSIC -> AutoDeckKiaVehicleMediaGlyphs.folder()
    AudioPlaybackSource.BLUETOOTH_A2DP -> AutoDeckKiaVehicleMediaGlyphs.bluetooth(connected = true)
    AudioPlaybackSource.ANDROID_AUTO -> AutoDeckKiaVehicleMediaGlyphs.car()
    AudioPlaybackSource.APPLE_CARPLAY -> AutoDeckKiaVehicleMediaGlyphs.smartphone()
    AudioPlaybackSource.SYSTEM_GLOBAL -> AutoDeckKiaVehicleMediaGlyphs.speaker()
}
