package com.example.ui.dock

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.dock.DockIntegrationStatus
import com.example.dock.LiquidDockLayoutMode
import com.example.dock.ResolvedUniversalDockItem
import com.example.dock.SmartAppDockConfig
import com.example.dock.SmartAppDockPosition
import com.example.dock.UniversalMediaDockResolver
import com.example.launcher.InstalledApp
import com.example.media.ExternalAudioSourceType
import com.example.media.MediaUiState
import com.example.system.LocalUiSoundFeedback
import com.example.system.SystemStatusState
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.StyledAppIcon
import com.example.ui.media.LiquidGlassPanel
import com.example.ui.media.LiquidGlassTokens
import com.example.ui.theme.LocalAutoDeckTheme

/**
 * Floating CarPlay-inspired Liquid Glass navigation & integration sidebar dock.
 *
 * - Samples the blurred album-art wallpaper directly behind the glass capsule so genuine
 *   translucent refraction shows through (even on Android 10.1 head units).
 * - Displays the 5 core requested entries with honest availability & connection states:
 *   1. Android Auto (projection integration)
 *   2. Spotify
 *   3. YouTube Music
 *   4. Amazon Music
 *   5. Apple CarPlay (receiver bridge integration — honestly labeled)
 * - Supports Left/Right positioning, horizontal swipe-to-swap, Compact/Expanded density,
 *   configurable icon size/spacing, show/hide toggle, and custom pinned apps.
 */
@Composable
fun LiquidGlassDockSidebar(
    config: SmartAppDockConfig,
    effectivePosition: SmartAppDockPosition,
    systemStatus: SystemStatusState,
    installedApps: List<InstalledApp>,
    externalMediaState: MediaUiState,
    externalSourceType: ExternalAudioSourceType,
    tokens: LiquidGlassTokens,
    onSelectDockItem: (ResolvedUniversalDockItem) -> Unit,
    onSwapDockSide: (SmartAppDockPosition) -> Unit,
    onOpenHome: () -> Unit,
    onOpenCustomize: () -> Unit,
    modifier: Modifier = Modifier,
    connectedPhoneBatteryPercent: Int? = null,
    onOpenAppPicker: (() -> Unit)? = null
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    val items = remember(
        config.universalDockOrder,
        config.hiddenUniversalDockKeys,
        config.pinnedApps,
        installedApps,
        externalMediaState.isActiveSession,
        externalMediaState.isPlaying,
        externalMediaState.activePackageName,
        externalMediaState.detectedSessions,
        externalSourceType
    ) {
        UniversalMediaDockResolver.resolveItems(
            config = config,
            installedApps = installedApps,
            externalMediaState = externalMediaState,
            externalSourceType = externalSourceType
        )
    }

    val isExpanded = config.layoutMode == LiquidDockLayoutMode.EXPANDED
    val dockWidth = when {
        isExpanded && config.iconSize.iconDp >= 46 -> 124.dp
        isExpanded -> 112.dp
        config.iconSize.iconDp >= 46 -> 88.dp
        config.iconSize.iconDp <= 30 -> 72.dp
        else -> 80.dp
    }

    val iconDp = config.iconSize.iconDp.coerceIn(34, 48)
    val spacingDp = config.iconSpacingDp.dp
    var dragAccum by remember { mutableFloatStateOf(0f) }

    val capsuleBrush = if (config.liquidGlassStyleEnabled) {
        Brush.verticalGradient(listOf(tokens.dockTintTop, tokens.dockTintBottom))
    } else {
        Brush.verticalGradient(listOf(palette.panelTop, palette.panelMid))
    }

    val swipeModifier = Modifier.pointerInput(effectivePosition) {
        detectHorizontalDragGestures(
            onDragStart = { dragAccum = 0f },
            onDragCancel = { dragAccum = 0f },
            onDragEnd = {
                val threshold = 72f
                if (effectivePosition == SmartAppDockPosition.LEFT && dragAccum > threshold) {
                    onSwapDockSide(SmartAppDockPosition.RIGHT)
                } else if (effectivePosition == SmartAppDockPosition.RIGHT && dragAccum < -threshold) {
                    onSwapDockSide(SmartAppDockPosition.LEFT)
                }
                dragAccum = 0f
            },
            onHorizontalDrag = { _, dragAmount ->
                dragAccum += dragAmount
            }
        )
    }

    LiquidGlassPanel(
        tokens = tokens,
        shape = RoundedCornerShape(30.dp),
        elevation = if (config.liquidGlassStyleEnabled) 14.dp else 4.dp,
        borderWidth = 1.1.dp,
        sampleBackdrop = config.liquidGlassStyleEnabled,
        showGlassOptics = config.liquidGlassStyleEnabled,
        fillBrushOverride = capsuleBrush,
        modifier = modifier
            .width(dockWidth)
            .fillMaxHeight()
            .animateContentSize()
            .then(swipeModifier)
            .testTag("liquid_glass_dock_sidebar")
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Top live clock + signal bars + REAL connected phone battery percentage
            val validBattery = connectedPhoneBatteryPercent?.takeIf { it in 0..100 }
            if (config.showClockInDock) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.testTag("liquid_dock_clock_block")
                ) {
                    Text(
                        text = systemStatus.formattedTime.ifBlank { "--:--" },
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = if (isExpanded) 19.sp else 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.3).sp
                        ),
                        color = tokens.textPrimary,
                        maxLines = 1
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        SignalMiniBars(
                            tint = tokens.textPrimary.copy(alpha = 0.90f),
                            activeBars = if (systemStatus.isWifiConnected || systemStatus.isBluetoothConnected) 4 else 2
                        )
                        Text(
                            text = when {
                                systemStatus.isWifiConnected -> "Wi-Fi"
                                systemStatus.isBluetoothConnected -> "BT"
                                else -> "OFF"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = tokens.textPrimary.copy(alpha = 0.88f),
                            maxLines = 1
                        )
                    }
                    if (validBattery != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier
                                .padding(top = 1.dp)
                                .testTag("liquid_dock_phone_battery")
                        ) {
                            MiniPhoneBatteryGlyph(
                                percent = validBattery,
                                outlineTint = tokens.textPrimary.copy(alpha = 0.82f)
                            )
                            Text(
                                text = "$validBattery%",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.1).sp
                                ),
                                color = when {
                                    validBattery <= 15 -> Color(0xFFF87171)
                                    validBattery <= 25 -> Color(0xFFFBBF24)
                                    else -> tokens.textPrimary.copy(alpha = 0.92f)
                                },
                                maxLines = 1
                            )
                        }
                    }
                }
                GlassHairline(tokens = tokens)
            } else if (validBattery != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.testTag("liquid_dock_phone_battery")
                ) {
                    MiniPhoneBatteryGlyph(
                        percent = validBattery,
                        outlineTint = tokens.textPrimary.copy(alpha = 0.82f)
                    )
                    Text(
                        text = "$validBattery%",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = tokens.textPrimary.copy(alpha = 0.92f),
                        maxLines = 1
                    )
                }
                GlassHairline(tokens = tokens)
            }

            // Center vertical stack: Android Auto, Spotify, YouTube Music, Amazon Music, Apple CarPlay + custom apps
            val dockScrollState = rememberScrollState()
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    .drawWithContent {
                        drawContent()
                        val fadePx = 18.dp.toPx()
                        val h = size.height
                        if (h > fadePx * 2f && (dockScrollState.canScrollBackward || dockScrollState.canScrollForward)) {
                            val topStop = if (dockScrollState.canScrollBackward) (fadePx / h).coerceIn(0f, 0.25f) else 0f
                            val bottomStop = if (dockScrollState.canScrollForward) (1f - fadePx / h).coerceIn(0.75f, 1f) else 1f
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0f to if (dockScrollState.canScrollBackward) Color.Transparent else Color.Black,
                                        topStop to Color.Black,
                                        bottomStop to Color.Black,
                                        1f to if (dockScrollState.canScrollForward) Color.Transparent else Color.Black
                                    )
                                ),
                                blendMode = BlendMode.DstIn
                            )
                        }
                    }
                    .verticalScroll(dockScrollState),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacingDp.coerceAtMost(12.dp), Alignment.CenterVertically)
            ) {
                items.forEach { item ->
                    UniversalDockItemTile(
                        item = item,
                        iconSizeDp = if (isExpanded) (iconDp - 2).coerceAtLeast(36) else iconDp.coerceAtLeast(42).coerceAtMost(46),
                        showLabel = config.showLabels && isExpanded,
                        tokens = tokens,
                        onClick = {
                            playUiClick()
                            onSelectDockItem(item)
                        }
                    )
                }

                if (config.showShortcutsInDock) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                playUiClick()
                                if (onOpenAppPicker != null) {
                                    onOpenAppPicker()
                                } else {
                                    onOpenCustomize()
                                }
                            }
                            .testTag("liquid_dock_customize_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(Color.White.copy(alpha = if (tokens.isLight) 0.40f else 0.12f))
                                .border(0.85.dp, tokens.glassBorderHighlight.copy(alpha = if (tokens.isLight) 0.65f else 0.42f), RoundedCornerShape(13.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (onOpenAppPicker != null) {
                                    AutoDeckKiaNavGlyphs.add()
                                } else {
                                    AutoDeckKiaNavGlyphs.tune()
                                },
                                contentDescription = stringResource(R.string.liquid_media_select_dock_apps),
                                tint = tokens.textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            GlassHairline(tokens = tokens)

            // Drag-grip pill + quick Left <-> Right swap button
            val targetSide = if (effectivePosition == SmartAppDockPosition.LEFT) {
                SmartAppDockPosition.RIGHT
            } else {
                SmartAppDockPosition.LEFT
            }
            Column(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(width = 48.dp, height = 38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        playUiClick()
                        onSwapDockSide(targetSide)
                    }
                    .testTag("liquid_dock_swap_side_button"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(20.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(tokens.textSecondary.copy(alpha = 0.48f))
                )
                Spacer(modifier = Modifier.height(2.dp))
                Icon(
                    imageVector = if (effectivePosition == SmartAppDockPosition.LEFT) {
                        AutoDeckKiaNavGlyphs.chevronRight()
                    } else {
                        AutoDeckKiaNavGlyphs.chevronLeft()
                    },
                    contentDescription = stringResource(
                        if (targetSide == SmartAppDockPosition.RIGHT) {
                            R.string.liquid_media_move_dock_right
                        } else {
                            R.string.liquid_media_move_dock_left
                        }
                    ),
                    tint = tokens.textPrimary.copy(alpha = 0.85f),
                    modifier = Modifier.size(16.dp)
                )
            }

            // Bottom rounded-square Home button matching Apple CarPlay reference
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = if (tokens.isLight) 0.48f else 0.13f),
                                Color.White.copy(alpha = if (tokens.isLight) 0.22f else 0.04f)
                            )
                        )
                    )
                    .border(
                        width = 0.85.dp,
                        color = tokens.glassBorderHighlight.copy(alpha = if (tokens.isLight) 0.62f else 0.34f),
                        shape = RoundedCornerShape(16.dp)
                    )
                    .clickable {
                        playUiClick()
                        onOpenHome()
                    }
                    .testTag("liquid_dock_home_button"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(21.dp)
                        .border(
                            width = 2.dp,
                            color = tokens.textPrimary.copy(alpha = 0.92f),
                            shape = RoundedCornerShape(6.dp)
                        )
                )
            }
        }
    }
}

@Composable
private fun GlassHairline(tokens: LiquidGlassTokens) {
    Box(
        modifier = Modifier
            .fillMaxWidth(0.62f)
            .height(0.75.dp)
            .background(
                Brush.horizontalGradient(
                    listOf(
                        Color.Transparent,
                        tokens.glassBorderHighlight.copy(alpha = if (tokens.isLight) 0.42f else 0.22f),
                        Color.Transparent
                    )
                )
            )
    )
}

@Composable
private fun UniversalDockItemTile(
    item: ResolvedUniversalDockItem,
    iconSizeDp: Int,
    showLabel: Boolean,
    tokens: LiquidGlassTokens,
    onClick: () -> Unit
) {
    val tileShape = RoundedCornerShape(13.dp)
    val isActiveNow = item.status == DockIntegrationStatus.PLAYING || item.status == DockIntegrationStatus.CONNECTED
    val dotColor = when (item.status) {
        DockIntegrationStatus.PLAYING -> Color(0xFF4ADE80)
        DockIntegrationStatus.CONNECTED -> Color(0xFF38BDF8)
        DockIntegrationStatus.INSTALLED,
        DockIntegrationStatus.AVAILABLE -> Color.White.copy(alpha = 0.65f)
        DockIntegrationStatus.NOT_INSTALLED -> Color.Transparent
    }
    val tag = item.coreKey?.let { "liquid_dock_core_${it.key}" } ?: "liquid_dock_app_${item.packageName}"

    Column(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .alpha(if (item.isAvailable || item.isInstalled) 1f else 0.78f)
            .padding(vertical = 2.dp, horizontal = 2.dp)
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(modifier = Modifier.size((iconSizeDp + 4).dp), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(iconSizeDp.dp)
                    .clip(tileShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = if (tokens.isLight) 0.65f else 0.18f),
                                Color.White.copy(alpha = if (tokens.isLight) 0.36f else 0.07f)
                            )
                        )
                    )
                    .border(
                        width = if (isActiveNow) 1.4.dp else 0.85.dp,
                        color = if (isActiveNow) dotColor else tokens.glassBorderHighlight.copy(alpha = if (tokens.isLight) 0.52f else 0.34f),
                        shape = tileShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                when {
                    item.isInstalled && item.installedApp?.icon != null -> {
                        StyledAppIcon(
                            drawable = item.installedApp.icon,
                            contentDescription = item.label,
                            cacheKey = item.installedApp.uniqueKey,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    item.coreKey != null -> {
                        UniversalMediaBrandGlyph(
                            coreKey = item.coreKey,
                            muted = item.status == DockIntegrationStatus.NOT_INSTALLED,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    else -> {
                        val initial = item.label.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            tokens.accent.copy(alpha = 0.55f),
                                            tokens.accent.copy(alpha = 0.25f)
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = initial,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = (iconSizeDp * 0.44f).sp
                                ),
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Honest status indicator badge (green dot for Playing, cyan for Connected, hollow ring if unavailable)
            if (item.status != DockIntegrationStatus.NOT_INSTALLED) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0A1018))
                        .padding(1.5.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
        }

        if (showLabel) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = item.label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = if (isActiveNow) FontWeight.Bold else FontWeight.SemiBold,
                    lineHeight = 11.sp
                ),
                color = tokens.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Text(
                text = item.status.shortLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 9.sp
                ),
                color = if (isActiveNow) dotColor else tokens.textTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun SignalMiniBars(
    tint: Color,
    activeBars: Int
) {
    Canvas(modifier = Modifier.size(width = 14.dp, height = 9.dp)) {
        val barWidth = size.width / 6f
        val gap = barWidth * 0.55f
        for (i in 0 until 4) {
            val h = size.height * (0.35f + i * 0.21f)
            drawRoundRect(
                color = if (i < activeBars) tint else tint.copy(alpha = 0.28f),
                topLeft = Offset(x = i * (barWidth + gap), y = size.height - h),
                size = Size(width = barWidth, height = h),
                cornerRadius = CornerRadius(1.5f, 1.5f)
            )
        }
    }
}

@Composable
private fun MiniPhoneBatteryGlyph(
    percent: Int,
    outlineTint: Color
) {
    val clamped = percent.coerceIn(0, 100)
    val fillColor = when {
        clamped <= 15 -> Color(0xFFF87171)
        clamped <= 25 -> Color(0xFFFBBF24)
        else -> Color(0xFF4ADE80)
    }
    Canvas(modifier = Modifier.size(width = 16.dp, height = 9.dp)) {
        val capW = 2f
        val bodyW = size.width - capW - 1.5f
        val bodyH = size.height - 1f
        val topY = 0.5f
        drawRoundRect(
            color = outlineTint.copy(alpha = 0.45f),
            topLeft = Offset(0f, topY),
            size = Size(bodyW, bodyH),
            cornerRadius = CornerRadius(2.2f, 2.2f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.25f)
        )
        // Terminal cap
        drawRoundRect(
            color = outlineTint.copy(alpha = 0.65f),
            topLeft = Offset(bodyW + 1f, size.height * 0.28f),
            size = Size(capW, size.height * 0.44f),
            cornerRadius = CornerRadius(1f, 1f)
        )
        val innerPad = 1.8f
        val maxFillW = (bodyW - innerPad * 2f).coerceAtLeast(1f)
        val fillW = (maxFillW * (clamped / 100f)).coerceAtLeast(if (clamped > 0) 2f else 0f)
        if (fillW > 0f) {
            drawRoundRect(
                color = fillColor,
                topLeft = Offset(innerPad, topY + innerPad),
                size = Size(fillW, (bodyH - innerPad * 2f).coerceAtLeast(1f)),
                cornerRadius = CornerRadius(1.2f, 1.2f)
            )
        }
    }
}
