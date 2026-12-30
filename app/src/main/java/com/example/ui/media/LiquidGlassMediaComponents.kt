package com.example.ui.media

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.dock.ResolvedUniversalDockItem
import com.example.dock.SmartAppDockConfig
import com.example.dock.SmartAppDockEngine
import com.example.dock.SmartAppDockPosition
import com.example.dock.UniversalMediaDockKey
import com.example.media.DetectedMediaSession
import com.example.media.MediaSessionBridge
import com.example.music.UsbAudioTrack
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs

/**
 * Iconic floating Apple CarPlay Liquid Glass transport controls (Previous / Play-Pause / Next).
 * Sit openly over the blurred album-art wallpaper with delicate translucent orb backing so the
 * glowing artwork shines right through the transport cluster — no bulky rectangular container box.
 */
@Composable
fun LiquidGlassTransportControls(
    isPlaying: Boolean,
    supportsPlayPause: Boolean,
    supportsPrevious: Boolean,
    supportsNext: Boolean,
    tokens: LiquidGlassTokens,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val sideSize = if (compact) 68.dp else 78.dp
    val centerSize = if (compact) 80.dp else 92.dp
    val gap = if (compact) 22.dp else 34.dp

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(gap)
    ) {
        FloatingGlassTransportOrb(
            tokens = tokens,
            diameter = sideSize,
            enabled = supportsPrevious,
            prominent = false,
            onClick = onPrevious,
            modifier = Modifier.testTag("liquid_media_prev_button")
        ) {
            Icon(
                imageVector = AutoDeckKiaVehicleMediaGlyphs.skipPrevious(),
                contentDescription = stringResource(R.string.cd_previous_track),
                tint = tokens.iconPrimary,
                modifier = Modifier.size(if (compact) 46.dp else 56.dp)
            )
        }

        FloatingGlassTransportOrb(
            tokens = tokens,
            diameter = centerSize,
            enabled = supportsPlayPause,
            prominent = true,
            onClick = onPlayPause,
            modifier = Modifier.testTag("liquid_media_play_pause_button")
        ) {
            Icon(
                imageVector = if (isPlaying) {
                    AutoDeckKiaVehicleMediaGlyphs.pause()
                } else {
                    AutoDeckKiaVehicleMediaGlyphs.play()
                },
                contentDescription = stringResource(R.string.cd_play_pause),
                tint = tokens.iconPrimary,
                modifier = Modifier.size(if (compact) 54.dp else 66.dp)
            )
        }

        FloatingGlassTransportOrb(
            tokens = tokens,
            diameter = sideSize,
            enabled = supportsNext,
            prominent = false,
            onClick = onNext,
            modifier = Modifier.testTag("liquid_media_next_button")
        ) {
            Icon(
                imageVector = AutoDeckKiaVehicleMediaGlyphs.skipNext(),
                contentDescription = stringResource(R.string.cd_next_track),
                tint = tokens.iconPrimary,
                modifier = Modifier.size(if (compact) 46.dp else 56.dp)
            )
        }
    }
}

@Composable
private fun FloatingGlassTransportOrb(
    tokens: LiquidGlassTokens,
    diameter: Dp,
    enabled: Boolean,
    prominent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.90f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "lg_transport_scale"
    )
    val safeSize = diameter.coerceAtLeast(48.dp)

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(safeSize)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.42f
            }
            .clip(CircleShape)
            .then(
                if (isPressed) {
                    Modifier
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = if (tokens.isLight) 0.42f else 0.24f),
                                    Color.White.copy(alpha = if (tokens.isLight) 0.18f else 0.08f)
                                )
                            )
                        )
                        .border(
                            width = 0.75.dp,
                            brush = Brush.verticalGradient(
                                listOf(
                                    tokens.glassBorderHighlight.copy(alpha = 0.42f),
                                    tokens.glassBorderEdge.copy(alpha = 0.14f)
                                )
                            ),
                            shape = CircleShape
                        )
                } else {
                    Modifier
                }
            )
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = tokens.textPrimary),
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

/**
 * Full-width sleek Apple CarPlay Liquid Glass progress capsule scrubber (`1:21` ... rail ... `-3:15`).
 * Supports smooth tap & drag seeking with enlarged glowing glass thumb on interaction.
 */
@Composable
fun LiquidGlassProgressBar(
    positionMs: Long,
    durationMs: Long,
    supportsSeek: Boolean,
    tokens: LiquidGlassTokens,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeDuration = durationMs.coerceAtLeast(0L)
    val serverProgress = if (safeDuration > 0L) {
        (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val canSeek = supportsSeek && safeDuration > 0L
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }
    var barWidthPx by remember { mutableFloatStateOf(1f) }

    val displayFraction = if (isDragging) dragFraction else serverProgress
    val displayPosMs = if (isDragging && safeDuration > 0L) {
        (dragFraction * safeDuration).toLong()
    } else {
        positionMs.coerceAtLeast(0L)
    }
    val trackHeightDp by animateDpAsState(
        targetValue = if (isDragging) 12.dp else 9.dp,
        animationSpec = tween(150),
        label = "lg_scrubber_height"
    )
    val thumbRadiusDp by animateDpAsState(
        targetValue = if (isDragging) 10.dp else 0.dp,
        animationSpec = tween(150),
        label = "lg_scrubber_thumb"
    )

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = MediaSessionBridge.formatElapsed(displayPosMs),
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                letterSpacing = 0.2.sp
            ),
            color = if (safeDuration > 0L) tokens.textPrimary else tokens.textTertiary,
            maxLines = 1,
            modifier = Modifier
                .widthIn(min = 42.dp)
                .testTag("liquid_media_elapsed_time")
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .onSizeChanged { barWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .then(
                    if (canSeek) {
                        Modifier
                            .pointerInput(safeDuration) {
                                detectTapGestures { offset ->
                                    val next = (offset.x / barWidthPx).coerceIn(0f, 1f)
                                    onSeekTo((next * safeDuration).toLong())
                                }
                            }
                            .pointerInput(safeDuration) {
                                detectHorizontalDragGestures(
                                    onDragStart = { offset ->
                                        isDragging = true
                                        dragFraction = (offset.x / barWidthPx).coerceIn(0f, 1f)
                                    },
                                    onDragCancel = { isDragging = false },
                                    onDragEnd = {
                                        isDragging = false
                                        onSeekTo((dragFraction * safeDuration).toLong())
                                    },
                                    onHorizontalDrag = { change, _ ->
                                        change.consume()
                                        dragFraction = (change.position.x / barWidthPx).coerceIn(0f, 1f)
                                    }
                                )
                            }
                    } else {
                        Modifier
                    }
                )
                .testTag("liquid_media_progress_slider"),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxWidth().height(26.dp)) {
                val trackH = trackHeightDp.toPx()
                val cy = size.height * 0.5f
                val topY = cy - trackH * 0.5f
                val radius = CornerRadius(trackH * 0.5f, trackH * 0.5f)

                // Frosted translucent rail
                drawRoundRect(
                    color = tokens.trackBackground,
                    topLeft = Offset(0f, topY),
                    size = Size(size.width, trackH),
                    cornerRadius = radius
                )
                // Recessed lower shadow inside frosted rail for physical groove depth
                drawRoundRect(
                    color = Color.Black.copy(alpha = if (tokens.isLight) 0.12f else 0.28f),
                    topLeft = Offset(0f, topY + trackH * 0.5f),
                    size = Size(size.width, trackH * 0.5f),
                    cornerRadius = radius
                )
                // Glossy top sheen along rail
                drawRoundRect(
                    color = Color.White.copy(alpha = if (tokens.isLight) 0.42f else 0.20f),
                    topLeft = Offset(0f, topY),
                    size = Size(size.width, trackH * 0.42f),
                    cornerRadius = radius
                )

                val fillW = (size.width * displayFraction).coerceIn(0f, size.width)
                if (fillW > 2f) {
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(tokens.trackFillStart, tokens.trackFillEnd),
                            startX = 0f,
                            endX = fillW.coerceAtLeast(1f)
                        ),
                        topLeft = Offset(0f, topY),
                        size = Size(fillW, trackH),
                        cornerRadius = radius
                    )
                    // Specular gloss strip along active filled bar
                    drawRoundRect(
                        color = Color.White.copy(alpha = if (tokens.isLight) 0.30f else 0.38f),
                        topLeft = Offset(0f, topY),
                        size = Size(fillW, trackH * 0.36f),
                        cornerRadius = radius
                    )
                }

                // Expandable glowing glass thumb on drag
                val rPx = thumbRadiusDp.toPx()
                if (canSeek && rPx > 1f) {
                    val thumbX = fillW.coerceIn(rPx, size.width - rPx)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(tokens.accent.copy(alpha = 0.55f), Color.Transparent),
                            center = Offset(thumbX, cy),
                            radius = rPx * 2.2f
                        ),
                        radius = rPx * 2.2f,
                        center = Offset(thumbX, cy)
                    )
                    drawCircle(
                        color = if (tokens.isLight) tokens.textPrimary else Color.White,
                        radius = rPx,
                        center = Offset(thumbX, cy)
                    )
                }
            }
        }

        Text(
            text = MediaSessionBridge.formatRemaining(displayPosMs, safeDuration),
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                letterSpacing = 0.2.sp
            ),
            color = if (safeDuration > 0L) tokens.textSecondary else tokens.textTertiary,
            maxLines = 1,
            modifier = Modifier
                .widthIn(min = 50.dp)
                .testTag("liquid_media_remaining_time")
        )
    }
}

/**
 * Compact honest projection badge displayed automatically in Mode A (Android Auto) or Mode B
 * (CarPlay receiver bridge). Hidden in default Mode C.
 */
@Composable
fun LiquidGlassAdaptationBanner(
    mode: InterfaceAdaptationMode,
    tokens: LiquidGlassTokens,
    modifier: Modifier = Modifier
) {
    if (mode == InterfaceAdaptationMode.NATIVE_AUTODECK) return
    val accent = when (mode) {
        InterfaceAdaptationMode.ANDROID_AUTO_CONNECTED -> Color(0xFF4ADE80)
        InterfaceAdaptationMode.APPLE_CARPLAY_CONNECTED -> tokens.accent
        InterfaceAdaptationMode.NATIVE_AUTODECK -> tokens.accent
    }
    LiquidGlassPanel(
        tokens = tokens,
        shape = RoundedCornerShape(999.dp),
        elevation = 4.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("liquid_media_mode_banner_${mode.key}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Text(
                text = mode.badgeLabel,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = tokens.textPrimary,
                maxLines = 1
            )
            Text(
                text = "• ${mode.description}",
                style = MaterialTheme.typography.labelSmall,
                color = tokens.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/**
 * Frosted Liquid Glass popover showing active MediaSessions, honest source-identification note
 * (including Notification Access / Bluetooth AVRCP companion-app explanation), and native queue.
 */
@Composable
fun LiquidGlassQueueAndAppsDialog(
    tokens: LiquidGlassTokens,
    detectedSessions: List<DetectedMediaSession>,
    activePackageName: String,
    isNativeSourceActive: Boolean,
    nativeQueue: List<UsbAudioTrack>,
    currentNativeTrackId: String?,
    hasNotificationAccess: Boolean,
    onSelectSession: (String) -> Unit,
    onSelectNativeTrack: (UsbAudioTrack) -> Unit,
    onOpenNotificationAccessSettings: () -> Unit,
    onOpenMusicSources: () -> Unit,
    onDismiss: () -> Unit
) {
    val dialogWallpaper = LocalLiquidGlassWallpaper.current.copy(rootCoordinates = null)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        CompositionLocalProvider(LocalLiquidGlassWallpaper provides dialogWallpaper) {
        Box(modifier = Modifier.padding(16.dp)) {
        LiquidGlassPanel(
            tokens = tokens,
            shape = RoundedCornerShape(30.dp),
            elevation = 24.dp,
            borderWidth = 1.15.dp,
            sampleBackdrop = true,
            centeredWindowSampling = true,
            fillBrushOverride = Brush.verticalGradient(listOf(tokens.modalTintTop, tokens.modalTintBottom)),
            modifier = Modifier
                .fillMaxWidth(0.74f)
                .widthIn(min = 340.dp, max = 620.dp)
                .testTag("liquid_media_queue_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaVehicleMediaGlyphs.musicNote(),
                            contentDescription = null,
                            tint = tokens.accent,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = stringResource(R.string.liquid_media_queue_apps_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = tokens.textPrimary
                        )
                    }
                    LiquidGlassCircleButton(
                        tokens = tokens,
                        diameter = 48.dp,
                        sampleBackdrop = false,
                        onClick = onDismiss
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.close(),
                            contentDescription = "Close",
                            tint = tokens.iconPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 330.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        Text(
                            text = stringResource(R.string.liquid_media_detected_apps_heading),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = tokens.textSecondary
                        )
                    }

                    if (!hasNotificationAccess) {
                        item {
                            GlassModalActionCard(
                                tokens = tokens,
                                title = stringResource(R.string.liquid_media_notif_access_title),
                                subtitle = stringResource(R.string.liquid_media_notif_access_desc),
                                accentTint = Color(0xFFFBBF24),
                                testTag = "liquid_media_enable_notification_access",
                                onClick = onOpenNotificationAccessSettings
                            )
                        }
                    } else if (detectedSessions.isEmpty()) {
                        item {
                            Text(
                                text = stringResource(R.string.liquid_media_no_external_sessions),
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textTertiary,
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                        }
                    } else {
                        items(detectedSessions, key = { it.packageName }) { session ->
                            val isSelected = !isNativeSourceActive &&
                                session.packageName.equals(activePackageName, ignoreCase = true)
                            GlassModalRow(
                                tokens = tokens,
                                selected = isSelected,
                                dotColor = if (session.isPlaying) Color(0xFF4ADE80) else tokens.textTertiary,
                                title = session.appLabel.ifBlank { session.packageName },
                                subtitle = listOfNotNull(
                                    session.trackTitle.takeIf { it.isNotBlank() },
                                    session.artistName.takeIf { it.isNotBlank() }
                                ).joinToString(" • ").ifBlank {
                                    if (session.isPlaying) "Playing" else "Ready"
                                },
                                trailingLabel = if (isSelected) "Active" else null,
                                testTag = "liquid_media_session_${session.packageName}",
                                onClick = {
                                    onSelectSession(session.packageName)
                                    onDismiss()
                                }
                            )
                        }
                    }

                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = if (tokens.isLight) 0.36f else 0.05f))
                                .border(0.5.dp, tokens.glassBorderEdge.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.liquid_media_companion_note),
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.textSecondary
                            )
                        }
                    }

                    item {
                        HorizontalDivider(color = tokens.glassBorderEdge)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.liquid_media_queue_heading),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = tokens.textSecondary
                        )
                    }

                    if (nativeQueue.isEmpty()) {
                        item {
                            Text(
                                text = if (!isNativeSourceActive && activePackageName.isNotBlank()) {
                                    stringResource(R.string.liquid_media_external_queue_disclaimer)
                                } else {
                                    stringResource(R.string.liquid_media_queue_empty)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = tokens.textTertiary,
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                        }
                    } else {
                        items(nativeQueue.take(25), key = { it.uriString }) { track ->
                            val isCurrent = track.uriString == currentNativeTrackId
                            GlassModalRow(
                                tokens = tokens,
                                selected = isCurrent,
                                dotColor = if (isCurrent) tokens.accent else tokens.textTertiary.copy(alpha = 0.45f),
                                title = track.title,
                                subtitle = track.artist.ifBlank { track.album },
                                trailingLabel = MediaSessionBridge.formatElapsed(track.durationMs),
                                testTag = "liquid_media_queue_track_${track.uriString}",
                                onClick = {
                                    onSelectNativeTrack(track)
                                    onDismiss()
                                }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LiquidGlassPillButton(
                        tokens = tokens,
                        sampleBackdrop = false,
                        onClick = {
                            onDismiss()
                            onOpenMusicSources()
                        },
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.liquid_media_open_sources),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = tokens.accent
                        )
                    }
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("liquid_media_queue_done")
                    ) {
                        Text("Done", color = tokens.textPrimary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        }
        }
    }
}

/**
 * Frosted Liquid Glass popover for Sound Studio, Visualizer, Music Sources, Dock side/visibility,
 * AND inline quick reorder/visibility for the 5 core dock entries (Android Auto, Spotify,
 * YouTube Music, Amazon Music, Apple CarPlay).
 */
@Composable
fun LiquidGlassMoreOptionsDialog(
    tokens: LiquidGlassTokens,
    dockConfig: SmartAppDockConfig,
    effectiveDockPosition: SmartAppDockPosition,
    adaptationMode: InterfaceAdaptationMode,
    activeAudioProfileName: String,
    isExternalAppActive: Boolean,
    onOpenSoundStudio: () -> Unit,
    onOpenVisualizer: () -> Unit,
    onOpenMusicSources: () -> Unit,
    onOpenDockCustomizer: () -> Unit,
    onUpdateDockConfig: (SmartAppDockConfig) -> Unit,
    onDismiss: () -> Unit,
    onOpenDockAppPicker: (() -> Unit)? = null
) {
    val oppositeSide = if (effectiveDockPosition == SmartAppDockPosition.LEFT) {
        SmartAppDockPosition.RIGHT
    } else {
        SmartAppDockPosition.LEFT
    }
    val orderedCore = dockConfig.sanitized().universalDockOrder.mapNotNull { UniversalMediaDockKey.fromKey(it) }

    val dialogWallpaper = LocalLiquidGlassWallpaper.current.copy(rootCoordinates = null)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        CompositionLocalProvider(LocalLiquidGlassWallpaper provides dialogWallpaper) {
        Box(modifier = Modifier.padding(16.dp)) {
        LiquidGlassPanel(
            tokens = tokens,
            shape = RoundedCornerShape(30.dp),
            elevation = 24.dp,
            borderWidth = 1.15.dp,
            sampleBackdrop = true,
            centeredWindowSampling = true,
            fillBrushOverride = Brush.verticalGradient(listOf(tokens.modalTintTop, tokens.modalTintBottom)),
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .widthIn(min = 340.dp, max = 590.dp)
                .testTag("liquid_media_more_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.liquid_media_more_options_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = tokens.textPrimary
                    )
                    LiquidGlassCircleButton(
                        tokens = tokens,
                        diameter = 48.dp,
                        sampleBackdrop = false,
                        onClick = onDismiss
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.close(),
                            contentDescription = "Close",
                            tint = tokens.iconPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onOpenDockAppPicker != null) {
                        item {
                            GlassModalActionCard(
                                tokens = tokens,
                                title = stringResource(R.string.liquid_media_select_dock_apps),
                                subtitle = "Pick any installed Android apps to show in the Liquid Glass dock",
                                accentTint = tokens.accent,
                                testTag = "liquid_media_opt_select_dock_apps",
                                onClick = { onDismiss(); onOpenDockAppPicker() }
                            )
                        }
                    }
                    item {
                        GlassModalActionCard(
                            tokens = tokens,
                            title = "Sound Studio • $activeAudioProfileName",
                            subtitle = if (isExternalAppActive) {
                                "Equalizer & profiles (external-app DSP depends on Android audio session)"
                            } else {
                                "Equalizer, bass, balance & saved audio profiles"
                            },
                            testTag = "liquid_media_opt_sound_studio",
                            onClick = { onDismiss(); onOpenSoundStudio() }
                        )
                    }
                    item {
                        GlassModalActionCard(
                            tokens = tokens,
                            title = stringResource(R.string.liquid_media_opt_visualizer),
                            subtitle = "Full-screen Music Visualizer Studio",
                            testTag = "liquid_media_opt_visualizer",
                            onClick = { onDismiss(); onOpenVisualizer() }
                        )
                    }
                    item {
                        GlassModalActionCard(
                            tokens = tokens,
                            title = stringResource(R.string.liquid_media_open_sources),
                            subtitle = "USB drives, local storage, Bluetooth & video",
                            testTag = "liquid_media_opt_sources",
                            onClick = { onDismiss(); onOpenMusicSources() }
                        )
                    }
                    item {
                        GlassModalActionCard(
                            tokens = tokens,
                            title = stringResource(
                                if (oppositeSide == SmartAppDockPosition.RIGHT) {
                                    R.string.liquid_media_move_dock_right
                                } else {
                                    R.string.liquid_media_move_dock_left
                                }
                            ),
                            subtitle = "Currently on ${effectiveDockPosition.label} edge",
                            testTag = "liquid_media_opt_swap_dock",
                            onClick = {
                                onUpdateDockConfig(SmartAppDockEngine.applyManualPosition(dockConfig, oppositeSide))
                                onDismiss()
                            }
                        )
                    }
                    item {
                        GlassModalActionCard(
                            tokens = tokens,
                            title = if (dockConfig.isVisible) "Hide Liquid Glass Dock" else "Show Liquid Glass Dock",
                            subtitle = "Always restorable from Settings or More Options",
                            testTag = "liquid_media_opt_toggle_dock",
                            onClick = {
                                onUpdateDockConfig(dockConfig.copy(isVisible = !dockConfig.isVisible))
                                onDismiss()
                            }
                        )
                    }
                    item {
                        GlassModalActionCard(
                            tokens = tokens,
                            title = "Customize Dock Apps & Layout",
                            subtitle = "RHD/LHD auto mode, compact/expanded, spacing & custom apps",
                            testTag = "liquid_media_opt_customize_dock",
                            onClick = { onDismiss(); onOpenDockCustomizer() }
                        )
                    }
                    item {
                        HorizontalDivider(color = tokens.glassBorderEdge)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Core Dock Order & Visibility",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = tokens.textSecondary
                        )
                    }
                    items(orderedCore, key = { it.key }) { core ->
                        val isVisible = core.key !in dockConfig.hiddenUniversalDockKeys
                        val idx = orderedCore.indexOf(core)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = if (tokens.isLight) 0.36f else 0.05f))
                                .border(0.5.dp, tokens.glassBorderEdge.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = core.displayName,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (isVisible) tokens.textPrimary else tokens.textTertiary
                                )
                                Text(
                                    text = if (core.isProjectionIntegration) "Projection integration" else "Music app",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.textTertiary
                                )
                            }
                            TextButton(
                                onClick = { onUpdateDockConfig(SmartAppDockEngine.moveUniversalDockKey(dockConfig, core.key, -1)) },
                                enabled = idx > 0,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) { Text("↑", color = if (idx > 0) tokens.textPrimary else tokens.textTertiary) }
                            TextButton(
                                onClick = { onUpdateDockConfig(SmartAppDockEngine.moveUniversalDockKey(dockConfig, core.key, +1)) },
                                enabled = idx < orderedCore.lastIndex,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) { Text("↓", color = if (idx < orderedCore.lastIndex) tokens.textPrimary else tokens.textTertiary) }
                            TextButton(
                                onClick = { onUpdateDockConfig(SmartAppDockEngine.toggleUniversalDockKeyVisible(dockConfig, core.key)) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("liquid_media_toggle_core_${core.key}")
                            ) { Text(if (isVisible) "Hide" else "Show", color = tokens.accent) }
                        }
                    }
                    item {
                        Text(
                            text = "${adaptationMode.badgeLabel} — ${adaptationMode.description}",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textTertiary,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }
        }
        }
    }
}

/**
 * Honest Liquid Glass info popover displayed when a user taps a dock shortcut that is not
 * installed on this head unit (or a projection integration needing phone setup).
 */
@Composable
fun LiquidGlassIntegrationInfoDialog(
    tokens: LiquidGlassTokens,
    item: ResolvedUniversalDockItem,
    onOpenMusicSources: () -> Unit,
    onDismiss: () -> Unit
) {
    val dialogWallpaper = LocalLiquidGlassWallpaper.current.copy(rootCoordinates = null)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        CompositionLocalProvider(LocalLiquidGlassWallpaper provides dialogWallpaper) {
        Box(modifier = Modifier.padding(16.dp)) {
        LiquidGlassPanel(
            tokens = tokens,
            shape = RoundedCornerShape(28.dp),
            elevation = 24.dp,
            borderWidth = 1.15.dp,
            sampleBackdrop = true,
            centeredWindowSampling = true,
            fillBrushOverride = Brush.verticalGradient(listOf(tokens.modalTintTop, tokens.modalTintBottom)),
            modifier = Modifier
                .fillMaxWidth(0.62f)
                .widthIn(min = 320.dp, max = 500.dp)
                .testTag("liquid_media_integration_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "${item.label} • ${item.status.shortLabel}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = tokens.textPrimary
                )
                Text(
                    text = item.statusDetail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.textSecondary
                )
                if (item.isProjection) {
                    Text(
                        text = "Android Auto and CarPlay are projection integrations rather than standalone music apps. Connect your phone via USB or a compatible wireless receiver bridge installed on this head unit.",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textTertiary
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { onDismiss(); onOpenMusicSources() },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text(stringResource(R.string.liquid_media_open_sources), color = tokens.accent)
                    }
                    Spacer(Modifier.width(8.dp))
                    LiquidGlassPillButton(
                        tokens = tokens,
                        sampleBackdrop = false,
                        onClick = onDismiss,
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
                    ) {
                        Text("OK", color = tokens.textPrimary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        }
        }
    }
}

@Composable
private fun GlassModalRow(
    tokens: LiquidGlassTokens,
    selected: Boolean,
    dotColor: Color,
    title: String,
    subtitle: String,
    trailingLabel: String?,
    testTag: String,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(shape)
            .background(
                if (selected) tokens.accent.copy(alpha = 0.20f)
                else Color.White.copy(alpha = if (tokens.isLight) 0.36f else 0.05f)
            )
            .border(
                width = if (selected) 0.8.dp else 0.5.dp,
                color = if (selected) tokens.accent.copy(alpha = 0.58f) else tokens.glassBorderEdge.copy(alpha = 0.65f),
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = tokens.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (!trailingLabel.isNullOrBlank()) {
                Text(
                    text = trailingLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (selected) tokens.accent else tokens.textTertiary
                )
            }
        }
    }
}

@Composable
private fun GlassModalActionCard(
    tokens: LiquidGlassTokens,
    title: String,
    subtitle: String,
    testTag: String,
    accentTint: Color? = null,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(shape)
            .background(Color.White.copy(alpha = if (tokens.isLight) 0.40f else 0.06f))
            .border(
                width = 0.5.dp,
                color = accentTint?.copy(alpha = 0.48f) ?: tokens.glassBorderEdge.copy(alpha = 0.65f),
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = accentTint ?: tokens.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = AutoDeckKiaNavGlyphs.chevronRight(),
                contentDescription = null,
                tint = tokens.textSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * Custom spatial/broadcast waves glyph `((•))` matching the uploaded Apple CarPlay reference
 * bottom-right audio control button.
 */
@Composable
fun SpatialWavesGlyph(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val dotRadius = size.minDimension * 0.115f
        drawCircle(
            color = tint,
            radius = dotRadius,
            center = Offset(cx, cy)
        )
        val strokeW = (size.minDimension * 0.082f).coerceAtLeast(1.8f)
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(
            width = strokeW,
            cap = androidx.compose.ui.graphics.StrokeCap.Round
        )
        // Inner pair of arcs
        val rInner = size.minDimension * 0.28f
        drawArc(
            color = tint,
            startAngle = -52f,
            sweepAngle = 104f,
            useCenter = false,
            topLeft = Offset(cx - rInner, cy - rInner),
            size = Size(rInner * 2f, rInner * 2f),
            style = stroke
        )
        drawArc(
            color = tint,
            startAngle = 128f,
            sweepAngle = 104f,
            useCenter = false,
            topLeft = Offset(cx - rInner, cy - rInner),
            size = Size(rInner * 2f, rInner * 2f),
            style = stroke
        )
        // Outer pair of arcs
        val rOuter = size.minDimension * 0.44f
        drawArc(
            color = tint,
            startAngle = -52f,
            sweepAngle = 104f,
            useCenter = false,
            topLeft = Offset(cx - rOuter, cy - rOuter),
            size = Size(rOuter * 2f, rOuter * 2f),
            style = stroke
        )
        drawArc(
            color = tint,
            startAngle = 128f,
            sweepAngle = 104f,
            useCenter = false,
            topLeft = Offset(cx - rOuter, cy - rOuter),
            size = Size(rOuter * 2f, rOuter * 2f),
            style = stroke
        )
    }
}
