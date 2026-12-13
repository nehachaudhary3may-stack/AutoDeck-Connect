package com.example.ui.welcome

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.system.LocalUiSoundFeedback
import com.example.ui.theme.OemBorderSubtle
import com.example.ui.theme.OemNavyDeep
import com.example.ui.theme.OemPureWhite
import kotlinx.coroutines.delay

private val HyundaiWelcomeCanvasColor = Color(0xFF00001A)

/**
 * STAGE 1 — HYUNDAI WELCOME SCREEN
 *
 * Preserves the exact layout, original deep midnight background (#00001A), supplied Hyundai
 * logo, supplied Hyundai Creta SUV image, and smooth fade-in animation from the user's design,
 * while dynamically rendering the driver's saved name from AutoDeck Settings.
 *
 * Contains NO safety warning (safety reminder is strictly Stage 3 after Welcome Animation).
 */
@Composable
fun HyundaiWelcomeOverlay(
    driverName: String,
    sequenceId: Long,
    onContinueEarly: () -> Unit,
    modifier: Modifier = Modifier
) {
    val playUiClick = LocalUiSoundFeedback.current

    var showContinueButton by remember(sequenceId) { mutableStateOf(false) }
    val revealAlpha = remember(sequenceId) { Animatable(0f) }

    LaunchedEffect(sequenceId) {
        revealAlpha.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1550, easing = FastOutSlowInEasing)
        )
    }

    LaunchedEffect(showContinueButton) {
        if (showContinueButton) {
            delay(3000L)
            showContinueButton = false
        }
    }

    BackHandler(onBack = onContinueEarly)

    val tapInteraction = remember { MutableInteractionSource() }
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(HyundaiWelcomeCanvasColor)
            .clickable(
                interactionSource = tapInteraction,
                indication = null,
                onClick = { showContinueButton = !showContinueButton }
            )
            .testTag("stage1_hyundai_welcome_overlay")
    ) {
        val h = maxHeight
        val isCompactHeight = h < 440.dp
        val logoHeight = (h * 0.115f).coerceIn(38.dp, 68.dp)
        val titleFontSize = (h.value * 0.088f).coerceIn(28f, 54f).sp
        val subtitleFontSize = (h.value * 0.072f).coerceIn(22f, 44f).sp

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = revealAlpha.value }
        ) {
            // Bottom-right: Supplied Hyundai Creta SUV positioned seamlessly on matching #00001A canvas
            Image(
                painter = painterResource(id = R.drawable.welcome_creta_hero),
                contentDescription = stringResource(R.string.cd_welcome_creta),
                contentScale = ContentScale.Fit,
                alignment = Alignment.BottomEnd,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .fillMaxWidth(0.54f)
                    .fillMaxHeight(0.62f)
                    .padding(end = 10.dp, bottom = 6.dp)
                    .testTag("stage1_creta_image")
            )

            // Top-left & upper-left: Supplied Hyundai logo + personalized driver welcome text
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .fillMaxWidth()
                    .padding(
                        start = if (isCompactHeight) 22.dp else 36.dp,
                        end = if (isCompactHeight) 22.dp else 36.dp,
                        top = if (isCompactHeight) 16.dp else 26.dp
                    )
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ambient_hyundai_logo),
                    contentDescription = stringResource(R.string.cd_ambient_logo),
                    contentScale = ContentScale.Fit,
                    alignment = Alignment.CenterStart,
                    modifier = Modifier
                        .height(logoHeight)
                        .testTag("stage1_hyundai_logo")
                )

                Spacer(modifier = Modifier.height(if (isCompactHeight) 8.dp else 14.dp))

                val greetingHeadline = if (driverName.isNotBlank()) {
                    stringResource(R.string.startup_welcome_title_named, driverName.trim())
                } else {
                    stringResource(R.string.startup_welcome_title_default)
                }

                Text(
                    text = greetingHeadline,
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontSize = titleFontSize,
                        lineHeight = titleFontSize * 1.15f,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp
                    ),
                    color = OemPureWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("stage1_welcome_title")
                )

                Spacer(modifier = Modifier.height(if (isCompactHeight) 6.dp else 10.dp))

                Text(
                    text = stringResource(R.string.startup_welcome_subtitle),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = subtitleFontSize,
                        lineHeight = subtitleFontSize * 1.18f,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.sp
                    ),
                    color = OemPureWhite.copy(alpha = 0.96f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("stage1_welcome_subtitle")
                )
            }
        }

        // Subtle tap-to-reveal Continue pill in bottom-left
        AnimatedVisibility(
            visible = showContinueButton,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(horizontal = 28.dp, vertical = 24.dp)
        ) {
            OutlinedButton(
                onClick = {
                    playUiClick()
                    onContinueEarly()
                },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, OemBorderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = OemNavyDeep.copy(alpha = 0.80f),
                    contentColor = OemPureWhite
                ),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("stage1_continue_button")
            ) {
                Text(
                    text = stringResource(R.string.startup_continue),
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
