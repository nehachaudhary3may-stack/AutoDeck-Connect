package com.example.ui.ambient

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.system.LocalUiSoundFeedback
import com.example.system.SystemStatusState
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.OemNavyDeep
import com.example.ui.theme.OemPureWhite
import com.example.ui.theme.ThemeDecorativeBackground

/**
 * AutoDeck 2.0 Ambient Mode Screensaver matching IMAGE 2:
 * - Deep midnight-purple canvas with the user's golden wave background artwork
 * - Upper-center chrome Hyundai emblem
 * - Upper-right circular white Back button returning smoothly to the Home screen
 * - Centered live Date & Day, large live Digital Clock (tabular numerals), and slogan
 * - 100% offline, full-screen immersive presentation with system Back support
 */
@Composable
fun AmbientModeOverlay(
    systemStatus: SystemStatusState,
    onBackToHome: () -> Unit,
    voiceCommandsEnabled: Boolean = false,
    onVoiceMicClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackToHome)

    val palette = LocalAutoDeckTheme.current
    val swallowTouchInteraction = remember { MutableInteractionSource() }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = swallowTouchInteraction,
                indication = null,
                onClick = {}
            )
            .testTag("ambient_mode_overlay")
    ) {
        // Earth at night orbital photograph background (scales cleanly across 16:9 / 16:10 / ultrawide head units)
        Image(
            painter = painterResource(id = R.drawable.img_ambient_earth_bg_1796554455463),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        if (palette.ambientTintOverlay != Color.Transparent) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.ambientTintOverlay)
            )
        }
        ThemeDecorativeBackground(palette = palette, intensity = 0.65f)

        val h = maxHeight
        val isCompactHeight = h < 440.dp
        val logoHeight = (h * 0.175f).coerceIn(60.dp, 124.dp)
        val dateFontSize = (h.value * 0.054f).coerceIn(20f, 34f).sp
        val clockFontSize = (h.value * 0.148f).coerceIn(52f, 102f).sp
        val sloganFontSize = (h.value * 0.044f).coerceIn(17f, 28f).sp
        val textReadabilityShadow = remember {
            Shadow(
                color = Color.Black.copy(alpha = 0.65f),
                offset = Offset(0f, 3f),
                blurRadius = 12f
            )
        }

        // Centered vertical stack matching uploaded screensaver layout & proportions
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height((h * 0.068f).coerceIn(16.dp, 46.dp)))

            // Upper-center chrome Hyundai emblem
            Image(
                painter = painterResource(id = R.drawable.ambient_hyundai_logo),
                contentDescription = stringResource(R.string.cd_ambient_logo),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .height(logoHeight)
                    .fillMaxWidth(0.32f)
                    .testTag("ambient_hyundai_logo")
            )

            Spacer(modifier = Modifier.height((h * 0.052f).coerceIn(12.dp, 36.dp)))

            // Live system date & day (e.g. "Sat, 05/12")
            Text(
                text = systemStatus.formattedDate,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = dateFontSize,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.4.sp,
                    shadow = textReadabilityShadow
                ),
                color = OemPureWhite,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("ambient_date_text")
            )

            Spacer(modifier = Modifier.height((h * 0.040f).coerceIn(10.dp, 28.dp)))

            // Large live digital clock (tabular numerals prevent jitter)
            Text(
                text = systemStatus.formattedTime,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = clockFontSize,
                    lineHeight = clockFontSize * 1.06f,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                    fontFeatureSettings = "tnum",
                    shadow = textReadabilityShadow
                ),
                color = OemPureWhite,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.testTag("ambient_clock_text")
            )

            Spacer(modifier = Modifier.height((h * 0.052f).coerceIn(12.dp, 34.dp)))

            // Brand slogan below clock
            Text(
                text = stringResource(R.string.home_slogan),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = sloganFontSize,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.4.sp,
                    shadow = textReadabilityShadow
                ),
                color = OemPureWhite,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("ambient_slogan_text")
            )
        }

        // Upper-right circular white Back button matching IMAGE 2
        val playUiClick = LocalUiSoundFeedback.current
        val backCd = stringResource(R.string.cd_ambient_back)
        val backInteraction = remember { MutableInteractionSource() }
        val isBackPressed by backInteraction.collectIsPressedAsState()
        val backScale by animateFloatAsState(
            targetValue = if (isBackPressed) 0.91f else 1f,
            animationSpec = spring(stiffness = Spring.StiffnessMedium),
            label = "ambient_back_scale"
        )
        val backBtnSize = if (isCompactHeight) 48.dp else 54.dp

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(
                    top = if (isCompactHeight) 16.dp else 26.dp,
                    end = if (isCompactHeight) 20.dp else 32.dp
                )
                .size(backBtnSize)
                .minimumInteractiveComponentSize()
                .graphicsLayer {
                    scaleX = backScale
                    scaleY = backScale
                }
                .shadow(elevation = 6.dp, shape = CircleShape)
                .clip(CircleShape)
                .background(OemPureWhite)
                .semantics { contentDescription = backCd }
                .clickable(
                    interactionSource = backInteraction,
                    indication = ripple(color = OemNavyDeep.copy(alpha = 0.22f)),
                    role = Role.Button,
                    onClick = {
                        playUiClick()
                        onBackToHome()
                    }
                )
                .testTag("ambient_back_button"),
            contentAlignment = Alignment.Center
        ) {
            AmbientReturnArrowIcon(
                color = OemNavyDeep,
                modifier = Modifier.size(if (isCompactHeight) 24.dp else 28.dp)
            )
        }

        if (voiceCommandsEnabled) {
            val micInteraction = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .padding(start = 24.dp, bottom = 20.dp)
                    .size(48.dp)
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(palette.backgroundTop.copy(alpha = 0.72f))
                    .border(BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)), CircleShape)
                    .clickable(
                        interactionSource = micInteraction,
                        indication = ripple(color = palette.accent.copy(alpha = 0.30f)),
                        role = Role.Button,
                        onClick = {
                            playUiClick()
                            onVoiceMicClick()
                        }
                    )
                    .testTag("ambient_voice_mic_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = stringResource(R.string.cd_voice_mic_button),
                    tint = palette.iconPrimary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

/**
 * Crisp curved return arrow matching IMAGE 2's top-right circular Back button.
 */
@Composable
private fun AmbientReturnArrowIcon(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokePx = (w * 0.115f).coerceAtLeast(2.2.dp.toPx())

        // Curved return shaft: starts lower-center, goes right, curves upward in a semicircle, goes left to arrow tip
        val topY = h * 0.36f
        val bottomY = h * 0.72f
        val radius = (bottomY - topY) / 2f
        val rightArcCenterX = w * 0.68f

        val shaftPath = Path().apply {
            moveTo(w * 0.44f, bottomY)
            lineTo(rightArcCenterX, bottomY)
            arcTo(
                rect = Rect(
                    left = rightArcCenterX - radius,
                    top = topY,
                    right = rightArcCenterX + radius,
                    bottom = bottomY
                ),
                startAngleDegrees = 90f,
                sweepAngleDegrees = -180f,
                forceMoveTo = false
            )
            lineTo(w * 0.22f, topY)
        }
        drawPath(
            path = shaftPath,
            color = color,
            style = Stroke(
                width = strokePx,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )

        // Left-pointing arrowhead at (w * 0.22f, topY)
        val arrowPath = Path().apply {
            moveTo(w * 0.36f, topY - h * 0.16f)
            lineTo(w * 0.20f, topY)
            lineTo(w * 0.36f, topY + h * 0.16f)
        }
        drawPath(
            path = arrowPath,
            color = color,
            style = Stroke(
                width = strokePx,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}
