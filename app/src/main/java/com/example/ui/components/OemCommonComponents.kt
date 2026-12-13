package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.system.LocalUiSoundFeedback
import com.example.system.SystemStatusState
import com.example.ui.theme.AutoDeckIconStyle
import com.example.ui.theme.AutoDeckThemeEngine
import com.example.ui.theme.LocalAutoDeckIconStyle
import com.example.ui.theme.LocalAutoDeckTheme

/**
 * Refined OEM card adapting cleanly to the active [LocalAutoDeckTheme] with crisp 1dp border
 * and smooth spring press-scale interaction when clickable.
 */
@Composable
fun OemPanelCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && isPressed) 0.975f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "oem_card_press_scale"
    )

    val playUiClick = LocalUiSoundFeedback.current
    val panelBrush = Brush.verticalGradient(
        colors = listOf(palette.panelTop, palette.panelBottom)
    )
    val clickableModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = ripple(color = palette.accent.copy(alpha = 0.22f)),
            onClick = {
                playUiClick()
                onClick()
            }
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(brush = panelBrush)
            .border(BorderStroke(1.dp, palette.borderSubtle), shape)
            .then(clickableModifier)
    ) {
        content()
    }
}

@Composable
fun OemHorizontalAccentDivider(modifier: Modifier = Modifier) {
    val palette = LocalAutoDeckTheme.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(
                Brush.horizontalGradient(
                    0.0f to Color.Transparent,
                    0.18f to palette.dividerMuted,
                    0.50f to palette.dividerGlowCenter,
                    0.82f to palette.dividerMuted,
                    1.0f to Color.Transparent
                )
            )
    )
}

@Composable
fun OemVerticalHairline(
    modifier: Modifier = Modifier,
    height: Dp = 28.dp
) {
    val palette = LocalAutoDeckTheme.current
    Box(
        modifier = modifier
            .width(1.dp)
            .height(height)
            .background(palette.borderSubtle)
    )
}

/**
 * Connectivity status icon that displays normally when connected, or with a crisp
 * diagonal strike-through with background knockout stroke when disconnected.
 */
@Composable
fun ConnectivityStatusIcon(
    icon: ImageVector,
    isConnected: Boolean,
    contentDescription: String,
    iconSize: Dp = 24.dp,
    knockoutColor: Color = LocalAutoDeckTheme.current.backgroundTop,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val tint = if (isConnected) palette.iconPrimary else palette.iconPrimary.copy(alpha = 0.56f)
    val slashColor = palette.iconPrimary.copy(alpha = 0.90f)
    Box(
        modifier = modifier.size(iconSize),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.fillMaxSize()
        )
        if (!isConnected) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val pad = size.minDimension * 0.08f
                val start = Offset(pad, pad)
                val end = Offset(size.width - pad, size.height - pad)
                drawLine(
                    color = knockoutColor,
                    start = start,
                    end = end,
                    strokeWidth = 4.4.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = slashColor,
                    start = start,
                    end = end,
                    strokeWidth = 2.0.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

/**
 * AutoDeck 2.0 Home Header matching IMAGE 1:
 * - Left: Live system time
 * - Center: Live system date (Sat, 05/12)
 * - Right: Power (Ambient Mode), Phone connectivity, Wi-Fi connectivity,
 *          Bluetooth connectivity, Hamburger Menu
 */
@Composable
fun AutoDeck2Header(
    systemStatus: SystemStatusState,
    horizontalPadding: Dp,
    isCompactHeight: Boolean,
    onPowerClick: () -> Unit,
    onBluetoothClick: () -> Unit,
    onMenuClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val headerHeight = if (isCompactHeight) 54.dp else 66.dp
    val headerTextStyle = MaterialTheme.typography.titleLarge.copy(
        fontSize = if (isCompactHeight) 18.sp else 23.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum",
        letterSpacing = 0.2.sp
    )
    val iconSize = if (isCompactHeight) 22.dp else 26.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
            .height(headerHeight)
            .padding(horizontal = horizontalPadding)
    ) {
        // Left: Live Time
        Text(
            text = systemStatus.formattedTime.ifBlank { "--:--" },
            style = headerTextStyle,
            color = palette.textPrimary,
            maxLines = 1,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .testTag("header_time_text")
        )

        // Center: Live Date (optically dead-center)
        Text(
            text = systemStatus.formattedDate.ifBlank { "---, --/--" },
            style = headerTextStyle.copy(fontWeight = FontWeight.Medium),
            color = palette.textPrimary.copy(alpha = 0.96f),
            maxLines = 1,
            modifier = Modifier
                .align(Alignment.Center)
                .testTag("header_date_text")
        )

        // Right cluster matching IMAGE 1 order: Power | Phone | Wi-Fi | Bluetooth | Hamburger
        Row(
            modifier = Modifier.align(Alignment.CenterEnd),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (isCompactHeight) 2.dp else 6.dp)
        ) {
            HeaderActionTouchTarget(
                onClick = onPowerClick,
                testTag = "header_power_button"
            ) {
                Icon(
                    imageVector = Icons.Rounded.PowerSettingsNew,
                    contentDescription = stringResource(R.string.cd_power_ambient),
                    tint = palette.iconPrimary,
                    modifier = Modifier.size(iconSize + 3.dp)
                )
            }

            HeaderActionTouchTarget(
                onClick = onBluetoothClick,
                testTag = "header_phone_status"
            ) {
                ConnectivityStatusIcon(
                    icon = Icons.Rounded.Smartphone,
                    isConnected = systemStatus.isPhoneConnected,
                    contentDescription = stringResource(
                        if (systemStatus.isPhoneConnected) {
                            R.string.cd_phone_connected
                        } else {
                            R.string.cd_phone_disconnected
                        }
                    ),
                    iconSize = iconSize
                )
            }

            Box(
                modifier = Modifier
                    .size(40.dp)
                    .testTag("header_wifi_status"),
                contentAlignment = Alignment.Center
            ) {
                ConnectivityStatusIcon(
                    icon = Icons.Rounded.Wifi,
                    isConnected = systemStatus.isWifiConnected,
                    contentDescription = stringResource(
                        if (systemStatus.isWifiConnected) {
                            R.string.cd_wifi_connected
                        } else {
                            R.string.cd_wifi_disconnected
                        }
                    ),
                    iconSize = iconSize + 1.dp
                )
            }

            HeaderActionTouchTarget(
                onClick = onBluetoothClick,
                testTag = "header_bluetooth_status"
            ) {
                ConnectivityStatusIcon(
                    icon = Icons.Rounded.Bluetooth,
                    isConnected = systemStatus.isBluetoothConnected,
                    contentDescription = stringResource(
                        if (systemStatus.isBluetoothConnected) {
                            R.string.cd_bluetooth_connected
                        } else {
                            R.string.cd_bluetooth_disconnected
                        }
                    ),
                    iconSize = iconSize
                )
            }

            val menuCd = stringResource(R.string.cd_header_menu)
            HeaderActionTouchTarget(
                onClick = onMenuClick,
                testTag = "header_menu_button"
            ) {
                OemHamburgerIcon(
                    color = palette.iconPrimary,
                    modifier = Modifier
                        .semantics { contentDescription = menuCd }
                        .size(
                            width = if (isCompactHeight) 24.dp else 28.dp,
                            height = if (isCompactHeight) 17.dp else 20.dp
                        )
                )
            }
        }
    }
}

@Composable
private fun HeaderActionTouchTarget(
    onClick: () -> Unit,
    testTag: String,
    content: @Composable () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "header_btn_scale"
    )
    Box(
        modifier = Modifier
            .size(44.dp)
            .minimumInteractiveComponentSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = palette.accent.copy(alpha = 0.25f)),
                onClick = {
                    playUiClick()
                    onClick()
                }
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun OemHamburgerIcon(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val strokePx = 2.4.dp.toPx()
        val yTop = strokePx / 2f
        val yMid = size.height / 2f
        val yBot = size.height - strokePx / 2f

        drawLine(
            color = color,
            start = Offset(0f, yTop),
            end = Offset(size.width, yTop),
            strokeWidth = strokePx,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(0f, yMid),
            end = Offset(size.width, yMid),
            strokeWidth = strokePx,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(0f, yBot),
            end = Offset(size.width, yBot),
            strokeWidth = strokePx,
            cap = StrokeCap.Round
        )
    }
}

/**
 * Secondary-screen top status bar (used on Launcher Settings and Installed Apps Drawer).
 */
@Composable
fun OemTopStatusBar(
    systemStatus: SystemStatusState,
    onHomeClick: () -> Unit,
    onLauncherSettingsClick: () -> Unit,
    onBluetoothClick: () -> Unit,
    isHomeHighlighted: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = {
                    playUiClick()
                    onHomeClick()
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("top_bar_home_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Home,
                    contentDescription = stringResource(R.string.cd_home_button),
                    tint = if (isHomeHighlighted) palette.iconPrimary else palette.textSecondary,
                    modifier = Modifier.size(26.dp)
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = {
                        playUiClick()
                        onLauncherSettingsClick()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("top_bar_launcher_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = stringResource(R.string.cd_launcher_settings),
                        tint = palette.textSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                IconButton(
                    onClick = {
                        playUiClick()
                        onBluetoothClick()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("top_bar_bluetooth_status")
                ) {
                    ConnectivityStatusIcon(
                        icon = Icons.Rounded.Bluetooth,
                        isConnected = systemStatus.isBluetoothConnected,
                        contentDescription = stringResource(R.string.cd_bluetooth_status),
                        iconSize = 21.dp
                    )
                }

                Box(
                    modifier = Modifier.size(36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    ConnectivityStatusIcon(
                        icon = Icons.Rounded.Wifi,
                        isConnected = systemStatus.isWifiConnected,
                        contentDescription = stringResource(R.string.cd_wifi_status),
                        iconSize = 21.dp
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))
                OemVerticalHairline(height = 20.dp)
                Spacer(modifier = Modifier.width(12.dp))

                Text(
                    text = systemStatus.formattedTime.ifBlank { "--:--" },
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Medium
                    ),
                    color = palette.textPrimary,
                    maxLines = 1,
                    modifier = Modifier.testTag("top_bar_clock_text")
                )
            }
        }
        OemHorizontalAccentDivider()
    }
}

/**
 * Resolves coordinated home emblem ink tint according to the active theme & icon pack.
 */
@Composable
private fun rememberEmblemPrimaryTint(): Color {
    val palette = LocalAutoDeckTheme.current
    val iconStyle = LocalAutoDeckIconStyle.current
    return when (iconStyle) {
        AutoDeckIconStyle.PREMIUM_GOLD_WHITE -> Color(0xFFF6D98B)
        AutoDeckIconStyle.MIDNIGHT_BLUE_WHITE -> Color(0xFFEAF4FF)
        AutoDeckIconStyle.BEIGE_PREMIUM -> Color(0xFF3A291C)
        AutoDeckIconStyle.FESTIVAL_THEMED -> AutoDeckThemeEngine.blendColors(palette.iconPrimary, palette.accentSoft, 0.25f)
        else -> palette.iconPrimary
    }
}

/**
 * Crisp high-resolution vector Android Auto directional "A" ribbon emblem, themed cleanly.
 */
@Composable
fun OemAndroidAutoEmblem(modifier: Modifier = Modifier) {
    val palette = LocalAutoDeckTheme.current
    val primaryInk = rememberEmblemPrimaryTint()
    val secondaryInk = AutoDeckThemeEngine.blendColors(primaryInk, palette.panelMid, 0.16f)
    val cutoutColor = palette.panelMid.copy(alpha = 0.45f)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        val outerRibbon = Path().apply {
            moveTo(w * 0.50f, h * 0.06f)
            cubicTo(w * 0.54f, h * 0.06f, w * 0.57f, h * 0.08f, w * 0.59f, h * 0.12f)
            lineTo(w * 0.92f, h * 0.72f)
            cubicTo(w * 0.95f, h * 0.78f, w * 0.91f, h * 0.85f, w * 0.84f, h * 0.85f)
            lineTo(w * 0.72f, h * 0.85f)
            lineTo(w * 0.50f, h * 0.44f)
            lineTo(w * 0.28f, h * 0.85f)
            lineTo(w * 0.16f, h * 0.85f)
            cubicTo(w * 0.09f, h * 0.85f, w * 0.05f, h * 0.78f, w * 0.08f, h * 0.72f)
            lineTo(w * 0.41f, h * 0.12f)
            cubicTo(w * 0.43f, h * 0.08f, w * 0.46f, h * 0.06f, w * 0.50f, h * 0.06f)
            close()
        }
        drawPath(
            path = outerRibbon,
            brush = Brush.verticalGradient(
                colors = listOf(primaryInk, secondaryInk),
                startY = h * 0.06f,
                endY = h * 0.86f
            )
        )

        val cutoutGap = Path().apply {
            moveTo(w * 0.50f, h * 0.30f)
            lineTo(w * 0.79f, h * 0.87f)
            lineTo(w * 0.50f, h * 0.76f)
            lineTo(w * 0.21f, h * 0.87f)
            close()
        }
        drawPath(
            path = cutoutGap,
            color = cutoutColor
        )

        val innerArrow = Path().apply {
            moveTo(w * 0.50f, h * 0.33f)
            lineTo(w * 0.80f, h * 0.90f)
            cubicTo(w * 0.81f, h * 0.92f, w * 0.79f, h * 0.94f, w * 0.76f, h * 0.93f)
            lineTo(w * 0.50f, h * 0.82f)
            lineTo(w * 0.24f, h * 0.93f)
            cubicTo(w * 0.21f, h * 0.94f, w * 0.19f, h * 0.92f, w * 0.20f, h * 0.90f)
            close()
        }
        drawPath(
            path = innerArrow,
            color = primaryInk
        )
    }
}

/**
 * Crisp high-resolution vector Radio icon matching IMAGE 1's clean automotive radio silhouette.
 */
@Composable
fun OemRadioEmblem(modifier: Modifier = Modifier) {
    val ink = rememberEmblemPrimaryTint()
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.055f, cap = StrokeCap.Round)

        drawCircle(
            color = ink,
            radius = w * 0.055f,
            center = Offset(w * 0.23f, h * 0.24f),
            style = stroke
        )
        drawLine(
            color = ink,
            start = Offset(w * 0.28f, h * 0.22f),
            end = Offset(w * 0.80f, h * 0.11f),
            strokeWidth = w * 0.055f,
            cap = StrokeCap.Round
        )

        drawRoundRect(
            color = ink,
            topLeft = Offset(w * 0.07f, h * 0.29f),
            size = Size(w * 0.86f, h * 0.59f),
            cornerRadius = CornerRadius(w * 0.10f, w * 0.10f),
            style = stroke
        )

        drawRoundRect(
            color = ink,
            topLeft = Offset(w * 0.17f, h * 0.39f),
            size = Size(w * 0.66f, h * 0.14f),
            cornerRadius = CornerRadius(w * 0.035f, w * 0.035f),
            style = stroke
        )
        drawLine(
            color = ink,
            start = Offset(w * 0.30f, h * 0.45f),
            end = Offset(w * 0.30f, h * 0.53f),
            strokeWidth = w * 0.048f,
            cap = StrokeCap.Round
        )

        drawCircle(
            color = ink,
            radius = w * 0.095f,
            center = Offset(w * 0.27f, h * 0.70f),
            style = stroke
        )

        drawLine(
            color = ink,
            start = Offset(w * 0.47f, h * 0.65f),
            end = Offset(w * 0.81f, h * 0.65f),
            strokeWidth = w * 0.052f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = ink,
            start = Offset(w * 0.47f, h * 0.76f),
            end = Offset(w * 0.81f, h * 0.76f),
            strokeWidth = w * 0.052f,
            cap = StrokeCap.Round
        )
    }
}

/**
 * Refined OEM Phone vector emblem inside an architectural themed frame.
 */
@Composable
fun OemPhoneEmblem(
    size: Dp,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val iconStyle = LocalAutoDeckIconStyle.current
    val ink = rememberEmblemPrimaryTint()
    val containerShape = if (iconStyle == AutoDeckIconStyle.ROUNDED) {
        CircleShape
    } else {
        RoundedCornerShape(size * 0.24f)
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(containerShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.panelElevated, palette.albumPlaceholderBg)
                )
            )
            .border(BorderStroke(1.dp, palette.borderSubtle), containerShape),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size * 0.72f)
                .clip(CircleShape)
                .border(BorderStroke(1.dp, palette.accent.copy(alpha = 0.28f)), CircleShape)
        )
        Icon(
            imageVector = Icons.Rounded.Call,
            contentDescription = stringResource(R.string.cd_phone_panel),
            tint = ink,
            modifier = Modifier.size(size * 0.46f)
        )
    }
}

/**
 * Refined OEM home tile vector emblem matching [OemPhoneEmblem] and [OemAppleCarPlayEmblem]
 * so Page 2 vertical cards share the exact same architectural OEM frame and theme ink as Page 1.
 */
@Composable
fun OemHomeTileEmblem(
    icon: ImageVector,
    contentDescription: String,
    size: Dp,
    isHighlighted: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val iconStyle = LocalAutoDeckIconStyle.current
    val ink = rememberEmblemPrimaryTint()
    val containerShape = if (iconStyle == AutoDeckIconStyle.ROUNDED) {
        CircleShape
    } else {
        RoundedCornerShape(size * 0.24f)
    }
    val ringColor = if (isHighlighted) {
        palette.accent.copy(alpha = 0.65f)
    } else {
        palette.accent.copy(alpha = 0.28f)
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(containerShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.panelElevated, palette.albumPlaceholderBg)
                )
            )
            .border(
                BorderStroke(
                    width = if (isHighlighted) 1.4.dp else 1.dp,
                    color = if (isHighlighted) palette.accent.copy(alpha = 0.55f) else palette.borderSubtle
                ),
                shape = containerShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size * 0.72f)
                .clip(CircleShape)
                .border(BorderStroke(1.dp, ringColor), CircleShape)
        )
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = ink,
            modifier = Modifier.size(size * 0.46f)
        )
    }
}

/**
 * Crisp high-resolution vector Apple CarPlay-inspired emblem (curved projection C-ring framing
 * a centered play triangle) inside an architectural themed frame matching AutoDeck's OEM style.
 */
@Composable
fun OemAppleCarPlayEmblem(
    size: Dp,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val iconStyle = LocalAutoDeckIconStyle.current
    val primaryInk = rememberEmblemPrimaryTint()
    val secondaryInk = AutoDeckThemeEngine.blendColors(primaryInk, palette.panelMid, 0.16f)
    val containerShape = if (iconStyle == AutoDeckIconStyle.ROUNDED) {
        CircleShape
    } else {
        RoundedCornerShape(size * 0.24f)
    }
    val cdText = stringResource(R.string.cd_apple_carplay_panel)

    Box(
        modifier = modifier
            .size(size)
            .clip(containerShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.panelElevated, palette.albumPlaceholderBg)
                )
            )
            .border(BorderStroke(1.dp, palette.borderSubtle), containerShape)
            .semantics { contentDescription = cdText },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize(0.74f)) {
            val w = this.size.width
            val h = this.size.height
            val strokePx = w * 0.105f
            val arcInset = strokePx * 0.72f

            // Curved CarPlay-inspired projection C-arc sweeping cleanly around the play glyph
            drawArc(
                brush = Brush.verticalGradient(listOf(primaryInk, secondaryInk)),
                startAngle = 42f,
                sweepAngle = 276f,
                useCenter = false,
                topLeft = Offset(arcInset, arcInset),
                size = Size(w - arcInset * 2f, h - arcInset * 2f),
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            // Centered rounded play triangle
            val playPath = Path().apply {
                val leftX = w * 0.42f
                val rightX = w * 0.76f
                val topY = h * 0.30f
                val midY = h * 0.50f
                val botY = h * 0.70f

                moveTo(leftX, topY + h * 0.04f)
                quadraticTo(leftX, topY, leftX + w * 0.05f, topY + h * 0.02f)
                lineTo(rightX - w * 0.03f, midY - h * 0.025f)
                quadraticTo(rightX + w * 0.01f, midY, rightX - w * 0.03f, midY + h * 0.025f)
                lineTo(leftX + w * 0.05f, botY - h * 0.02f)
                quadraticTo(leftX, botY, leftX, botY - h * 0.04f)
                close()
            }
            drawPath(
                path = playPath,
                brush = Brush.verticalGradient(
                    colors = listOf(primaryInk, secondaryInk),
                    startY = h * 0.28f,
                    endY = h * 0.72f
                )
            )
        }
    }
}

/**
 * High-craft OEM vinyl/audio disc vector placeholder when no media artwork is active.
 */
@Composable
fun OemAlbumArtPlaceholder(modifier: Modifier = Modifier) {
    val palette = LocalAutoDeckTheme.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(palette.panelElevated, palette.albumPlaceholderBg)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension * 0.39f
            drawCircle(
                color = palette.borderSubtle,
                radius = maxR,
                center = center,
                style = Stroke(width = 1.2.dp.toPx())
            )
            drawCircle(
                color = palette.accent.copy(alpha = 0.20f),
                radius = maxR * 0.68f,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )
        }
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = stringResource(R.string.cd_album_art),
            tint = palette.iconSubtle.copy(alpha = 0.85f),
            modifier = Modifier.fillMaxSize(0.40f)
        )
    }
}
