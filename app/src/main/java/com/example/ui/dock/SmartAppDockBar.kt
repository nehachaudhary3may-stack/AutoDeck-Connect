package com.example.ui.dock

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.dock.ResolvedSmartDockApp
import com.example.dock.SmartAppDockConfig
import com.example.dock.SmartAppDockEngine
import com.example.dock.SmartAppDockIconSize
import com.example.dock.SmartAppDockPosition
import com.example.launcher.InstalledApp
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.StyledAppIcon
import com.example.ui.theme.LocalAutoDeckTheme

/**
 * Persistent Smart App Dock placed in a layout-reserving edge container so it never overlaps
 * AutoDeck screen controls. Fully adapts to active AutoDeck Day/Night theme transitions.
 */
@Composable
fun SmartAppDockBar(
    config: SmartAppDockConfig,
    effectivePosition: SmartAppDockPosition,
    installedApps: List<InstalledApp>,
    onLaunchDockApp: (ResolvedSmartDockApp) -> Unit,
    onAddAppClick: () -> Unit,
    onCustomizeClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val items = remember(config.pinnedApps, installedApps) {
        SmartAppDockEngine.resolveDisplayItems(config, installedApps)
    }

    val edgeInsetsModifier = when (effectivePosition) {
        SmartAppDockPosition.BOTTOM -> Modifier.navigationBarsPadding().displayCutoutPadding()
        SmartAppDockPosition.TOP -> Modifier.statusBarsPadding().displayCutoutPadding()
        SmartAppDockPosition.LEFT -> Modifier.statusBarsPadding().navigationBarsPadding().displayCutoutPadding()
        SmartAppDockPosition.RIGHT -> Modifier.statusBarsPadding().navigationBarsPadding().displayCutoutPadding()
    }

    val bgBrush = if (effectivePosition.isVertical) {
        Brush.horizontalGradient(listOf(palette.panelTop, palette.panelMid))
    } else {
        Brush.verticalGradient(listOf(palette.panelTop, palette.panelMid))
    }

    Surface(
        color = palette.panelTop,
        modifier = modifier
            .then(
                if (effectivePosition.isVertical) Modifier.fillMaxHeight() else Modifier.fillMaxWidth()
            )
            .testTag("smart_app_dock_bar")
    ) {
        Box(
            modifier = Modifier
                .background(bgBrush)
                .then(edgeInsetsModifier)
        ) {
            // Subtle edge divider separating dock from main screen content
            when (effectivePosition) {
                SmartAppDockPosition.BOTTOM -> Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(palette.borderSubtle.copy(alpha = 0.7f))
                        .align(Alignment.TopCenter)
                )
                SmartAppDockPosition.TOP -> Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(palette.borderSubtle.copy(alpha = 0.7f))
                        .align(Alignment.BottomCenter)
                )
                SmartAppDockPosition.LEFT -> Box(
                    Modifier
                        .fillMaxHeight()
                        .width(1.dp)
                        .background(palette.borderSubtle.copy(alpha = 0.7f))
                        .align(Alignment.CenterEnd)
                )
                SmartAppDockPosition.RIGHT -> Box(
                    Modifier
                        .fillMaxHeight()
                        .width(1.dp)
                        .background(palette.borderSubtle.copy(alpha = 0.7f))
                        .align(Alignment.CenterStart)
                )
            }

            if (effectivePosition.isVertical) {
                VerticalDockContent(
                    items = items,
                    iconSize = config.iconSize,
                    showLabels = config.showLabels,
                    canAddMore = config.pinnedApps.size < SmartAppDockConfig.MAX_PINNED_APPS,
                    onLaunchDockApp = {
                        playUiClick()
                        onLaunchDockApp(it)
                    },
                    onAddAppClick = {
                        playUiClick()
                        onAddAppClick()
                    },
                    onCustomizeClick = {
                        playUiClick()
                        onCustomizeClick()
                    }
                )
            } else {
                HorizontalDockContent(
                    items = items,
                    iconSize = config.iconSize,
                    showLabels = config.showLabels,
                    canAddMore = config.pinnedApps.size < SmartAppDockConfig.MAX_PINNED_APPS,
                    onLaunchDockApp = {
                        playUiClick()
                        onLaunchDockApp(it)
                    },
                    onAddAppClick = {
                        playUiClick()
                        onAddAppClick()
                    },
                    onCustomizeClick = {
                        playUiClick()
                        onCustomizeClick()
                    }
                )
            }
        }
    }
}

@Composable
private fun HorizontalDockContent(
    items: List<ResolvedSmartDockApp>,
    iconSize: SmartAppDockIconSize,
    showLabels: Boolean,
    canAddMore: Boolean,
    onLaunchDockApp: (ResolvedSmartDockApp) -> Unit,
    onAddAppClick: () -> Unit,
    onCustomizeClick: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (items.isEmpty()) {
                Text(
                    text = stringResource(R.string.smart_app_dock_empty_hint),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            } else {
                items.forEach { item ->
                    DockAppTile(
                        item = item,
                        iconSize = iconSize,
                        showLabels = showLabels,
                        verticalDock = false,
                        onClick = { onLaunchDockApp(item) }
                    )
                }
            }
        }

        // Action cluster (Add App + Customize Dock)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (canAddMore) {
                Surface(
                    color = palette.panelElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("smart_app_dock_add_button")
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onAddAppClick)
                ) {
                    Box(
                        modifier = Modifier.size(48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.add(),
                            contentDescription = stringResource(R.string.smart_app_dock_add_app),
                            tint = palette.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            IconButton(
                onClick = onCustomizeClick,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("smart_app_dock_customize_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.tune(),
                    contentDescription = stringResource(R.string.smart_app_dock_customize),
                    tint = palette.iconPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun VerticalDockContent(
    items: List<ResolvedSmartDockApp>,
    iconSize: SmartAppDockIconSize,
    showLabels: Boolean,
    canAddMore: Boolean,
    onLaunchDockApp: (ResolvedSmartDockApp) -> Unit,
    onAddAppClick: () -> Unit,
    onCustomizeClick: () -> Unit
) {
    val dockWidth = when (iconSize) {
        SmartAppDockIconSize.COMPACT -> 64.dp
        SmartAppDockIconSize.STANDARD -> 72.dp
        SmartAppDockIconSize.LARGE -> 82.dp
    }
    val palette = LocalAutoDeckTheme.current

    Column(
        modifier = Modifier
            .width(dockWidth)
            .fillMaxHeight()
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items.forEach { item ->
                DockAppTile(
                    item = item,
                    iconSize = iconSize,
                    showLabels = showLabels,
                    verticalDock = true,
                    onClick = { onLaunchDockApp(item) }
                )
            }
        }

        if (canAddMore) {
            Surface(
                color = palette.panelElevated,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("smart_app_dock_add_button")
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onAddAppClick)
            ) {
                Box(
                    modifier = Modifier.size(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.add(),
                        contentDescription = stringResource(R.string.smart_app_dock_add_app),
                        tint = palette.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        IconButton(
            onClick = onCustomizeClick,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("smart_app_dock_customize_button")
        ) {
            Icon(
                imageVector = AutoDeckKiaNavGlyphs.tune(),
                contentDescription = stringResource(R.string.smart_app_dock_customize),
                tint = palette.iconPrimary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun DockAppTile(
    item: ResolvedSmartDockApp,
    iconSize: SmartAppDockIconSize,
    showLabels: Boolean,
    verticalDock: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val shape = RoundedCornerShape(14.dp)

    Surface(
        color = palette.panelElevated.copy(alpha = if (item.isInstalled) 0.92f else 0.55f),
        shape = shape,
        border = BorderStroke(
            width = 1.dp,
            color = if (item.isInstalled) palette.borderSubtle else palette.accent.copy(alpha = 0.5f)
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .then(
                if (verticalDock) Modifier.fillMaxWidth() else Modifier.widthIn(min = iconSize.tileMinDp.dp, max = 92.dp)
            )
            .alpha(if (item.isInstalled) 1f else 0.7f)
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag("smart_app_dock_item_${item.entry.packageName}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (item.isInstalled && item.installedApp != null) {
                StyledAppIcon(
                    drawable = item.installedApp.icon,
                    contentDescription = item.label,
                    cacheKey = item.installedApp.uniqueKey,
                    modifier = Modifier.size(iconSize.iconDp.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(iconSize.iconDp.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.panelMid),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.warning(),
                        contentDescription = stringResource(R.string.smart_app_dock_not_installed),
                        tint = palette.accent,
                        modifier = Modifier.size((iconSize.iconDp * 0.56f).dp)
                    )
                }
            }

            if (showLabels) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = if (item.isInstalled) item.label else "${item.label}!",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 12.sp
                    ),
                    color = if (item.isInstalled) palette.textPrimary else palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * Reserves exact edge space for [dockContent] without recreating or overlapping [mainContent]
 * when switching between Bottom, Top, Left, Right, or hidden states.
 */
@Composable
fun SmartAppDockScaffoldLayout(
    showDock: Boolean,
    effectivePosition: SmartAppDockPosition,
    dockContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    mainContent: @Composable () -> Unit
) {
    val consumeModifier = if (!showDock) {
        Modifier
    } else {
        when (effectivePosition) {
            SmartAppDockPosition.BOTTOM -> Modifier.consumeWindowInsets(WindowInsets.navigationBars)
            SmartAppDockPosition.TOP -> Modifier.consumeWindowInsets(WindowInsets.statusBars)
            SmartAppDockPosition.LEFT, SmartAppDockPosition.RIGHT ->
                Modifier
                    .consumeWindowInsets(WindowInsets.statusBars)
                    .consumeWindowInsets(WindowInsets.navigationBars)
        }
    }

    Layout(
        modifier = modifier.fillMaxSize(),
        content = {
            Box(modifier = Modifier.fillMaxSize().then(consumeModifier)) {
                mainContent()
            }
            if (showDock) {
                Box {
                    dockContent()
                }
            }
        }
    ) { measurables, constraints ->
        val totalW = constraints.maxWidth
        val totalH = constraints.maxHeight
        val mainMeasurable = measurables[0]
        val dockMeasurable = measurables.getOrNull(1)

        if (dockMeasurable == null) {
            val mainPlaceable = mainMeasurable.measure(constraints)
            return@Layout layout(totalW, totalH) {
                mainPlaceable.placeRelative(0, 0)
            }
        }

        if (effectivePosition.isVertical) {
            val maxDockW = (totalW * 0.2f).toInt().coerceAtLeast(1)
            val dockPlaceable = dockMeasurable.measure(
                Constraints(
                    minWidth = 0,
                    maxWidth = maxDockW,
                    minHeight = totalH,
                    maxHeight = totalH
                )
            )
            val mainW = (totalW - dockPlaceable.width).coerceAtLeast(0)
            val mainPlaceable = mainMeasurable.measure(Constraints.fixed(mainW, totalH))
            layout(totalW, totalH) {
                if (effectivePosition == SmartAppDockPosition.LEFT) {
                    dockPlaceable.placeRelative(0, 0)
                    mainPlaceable.placeRelative(dockPlaceable.width, 0)
                } else {
                    mainPlaceable.placeRelative(0, 0)
                    dockPlaceable.placeRelative(mainW, 0)
                }
            }
        } else {
            val maxDockH = (totalH * 0.26f).toInt().coerceAtLeast(1)
            val dockPlaceable = dockMeasurable.measure(
                Constraints(
                    minWidth = totalW,
                    maxWidth = totalW,
                    minHeight = 0,
                    maxHeight = maxDockH
                )
            )
            val mainH = (totalH - dockPlaceable.height).coerceAtLeast(0)
            val mainPlaceable = mainMeasurable.measure(Constraints.fixed(totalW, mainH))
            layout(totalW, totalH) {
                if (effectivePosition == SmartAppDockPosition.TOP) {
                    dockPlaceable.placeRelative(0, 0)
                    mainPlaceable.placeRelative(0, dockPlaceable.height)
                } else {
                    mainPlaceable.placeRelative(0, 0)
                    dockPlaceable.placeRelative(0, mainH)
                }
            }
        }
    }
}

