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
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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

import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import com.example.startup.StartupAnimationStyle
import com.example.startup.StartupBackgroundStyle
import com.example.startup.StartupExperienceConfig
import java.io.File

private val HyundaiWelcomeCanvasColor = Color(0xFF00001A)
private val ObsidianStudioTop = Color(0xFF141820)
private val ObsidianStudioBottom = Color(0xFF080A0F)
private val OceanAuroraTop = Color(0xFF051933)
private val OceanAuroraBottom = Color(0xFF030B18)
private val AmberHorizonTop = Color(0xFF28180C)
private val AmberHorizonBottom = Color(0xFF0E0908)
private val DaylightTitaniumTop = Color(0xFFEEF3FA)
private val DaylightTitaniumBottom = Color(0xFFD2DCEA)
private val DaylightTitaniumInk = Color(0xFF102038)
private val PulseGlowAccent = Color(0xFF3E8EFF)

/**
 * STAGE 1 — HYUNDAI WELCOME SCREEN
 *
 * Preserves the exact layout, original deep midnight background (#00001A), supplied Hyundai
 * logo, supplied Hyundai Creta SUV image, and smooth fade-in animation from the user's design,
 * while dynamically applying optional Startup Experience Studio customizations.
 *
 * Contains NO safety warning (safety reminder is strictly Stage 3 after Welcome Animation).
 */
@Composable
fun HyundaiWelcomeOverlay(
    driverName: String,
    sequenceId: Long,
    onContinueEarly: () -> Unit,
    modifier: Modifier = Modifier,
    config: StartupExperienceConfig = StartupExperienceConfig(),
    onSkipStartup: () -> Unit = onContinueEarly
) {
    val playUiClick = LocalUiSoundFeedback.current

    var showContinueButton by remember(sequenceId) { mutableStateOf(false) }
    val activeProfile = remember(config.driverProfiles, config.activeDriverProfileId) {
        config.activeProfile()
    }
    val effectiveDriverName = remember(config.driverProfiles, config.activeDriverProfileId, driverName) {
        config.resolvedDisplayName(driverName)
    }
    val effectiveDurationMs = remember(config.animationStyle, config.animationSpeed, config.animationPlaybackMode, config.skipStartupEnabled) {
        config.effectiveAnimationDurationMs()
    }
    val revealProgress = remember(sequenceId, config.animationStyle, effectiveDurationMs) {
        Animatable(if (effectiveDurationMs <= 0) 1f else 0f)
    }

    LaunchedEffect(sequenceId, config.animationStyle, effectiveDurationMs) {
        if (effectiveDurationMs <= 0) {
            revealProgress.snapTo(1f)
        } else {
            revealProgress.snapTo(0f)
            revealProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = effectiveDurationMs,
                    easing = FastOutSlowInEasing
                )
            )
        }
    }

    LaunchedEffect(showContinueButton) {
        if (showContinueButton) {
            delay(3000L)
            showContinueButton = false
        }
    }

    val customBitmap = remember(config.backgroundStyle, config.customBackgroundPath) {
        if (
            config.backgroundStyle == StartupBackgroundStyle.CUSTOM_PHOTO &&
            config.customBackgroundPath.isNotBlank()
        ) {
            val file = File(config.customBackgroundPath)
            if (file.exists()) {
                runCatching { BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() }.getOrNull()
            } else {
                null
            }
        } else {
            null
        }
    }

    BackHandler(onBack = onContinueEarly)

    val tapInteraction = remember { MutableInteractionSource() }
    val backgroundBrush = when (config.backgroundStyle) {
        StartupBackgroundStyle.CRETA_MIDNIGHT ->
            Brush.verticalGradient(listOf(HyundaiWelcomeCanvasColor, HyundaiWelcomeCanvasColor))
        StartupBackgroundStyle.OBSIDIAN_STUDIO ->
            Brush.verticalGradient(listOf(ObsidianStudioTop, ObsidianStudioBottom))
        StartupBackgroundStyle.OCEAN_AURORA ->
            Brush.verticalGradient(listOf(OceanAuroraTop, OceanAuroraBottom))
        StartupBackgroundStyle.AMBER_HORIZON ->
            Brush.verticalGradient(listOf(AmberHorizonTop, AmberHorizonBottom))
        StartupBackgroundStyle.DAYLIGHT_TITANIUM ->
            Brush.verticalGradient(listOf(DaylightTitaniumTop, DaylightTitaniumBottom))
        StartupBackgroundStyle.CUSTOM_PHOTO ->
            Brush.verticalGradient(listOf(HyundaiWelcomeCanvasColor, ObsidianStudioBottom))
    }
    val useLightBackdropInk = config.backgroundStyle.isLightBackdrop && customBitmap == null
    val welcomeTitleColor = if (useLightBackdropInk) DaylightTitaniumInk else OemPureWhite
    val welcomeSubtitleColor = if (useLightBackdropInk) {
        DaylightTitaniumInk.copy(alpha = 0.84f)
    } else {
        OemPureWhite.copy(alpha = 0.96f)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(backgroundBrush)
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

        if (customBitmap != null) {
            Image(
                bitmap = customBitmap,
                contentDescription = stringResource(R.string.startup_studio_custom_bg_cd),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
            )
        }

        if (config.animationStyle == StartupAnimationStyle.PULSE_GLOW) {
            val glowAlpha = (0.28f * revealProgress.value).coerceIn(0f, 0.28f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                PulseGlowAccent.copy(alpha = glowAlpha),
                                Color.Transparent
                            )
                        )
                    )
            )
        }

        val p = revealProgress.value
        val contentScale = when (config.animationStyle) {
            StartupAnimationStyle.ZOOM_HORIZON -> 0.92f + (0.08f * p)
            StartupAnimationStyle.PULSE_GLOW -> 0.97f + (0.03f * p)
            else -> 1f
        }
        val contentTranslationY = when (config.animationStyle) {
            StartupAnimationStyle.RISE_REVEAL -> (1f - p) * 44f
            else -> 0f
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = p
                    scaleX = contentScale
                    scaleY = contentScale
                    translationY = contentTranslationY
                }
        ) {
            // Bottom-right: Supplied Hyundai Creta SUV positioned seamlessly on matching #00001A canvas
            if (config.showVehicleHero) {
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
            }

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

                if (activeProfile != null) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = OemNavyDeep.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, OemBorderSubtle.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .padding(bottom = if (isCompactHeight) 6.dp else 10.dp)
                            .testTag("stage1_driver_profile_badge")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 6.dp, end = 12.dp, top = 4.dp, bottom = 4.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(if (isCompactHeight) 22.dp else 26.dp)
                                    .clip(CircleShape)
                                    .background(PulseGlowAccent.copy(alpha = 0.85f))
                            ) {
                                Text(
                                    text = activeProfile.initials,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = OemPureWhite,
                                    maxLines = 1
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (activeProfile.roleLabel.isNotBlank()) {
                                    "${activeProfile.displayName} • ${activeProfile.roleLabel}"
                                } else {
                                    activeProfile.displayName
                                },
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Medium
                                ),
                                color = OemPureWhite.copy(alpha = 0.92f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                val greetingHeadline = if (activeProfile != null || config.welcomeMessage.isNotBlank()) {
                    config.resolvedHeadline(driverName)
                } else if (effectiveDriverName.isNotBlank()) {
                    stringResource(R.string.startup_welcome_title_named, effectiveDriverName)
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
                    color = welcomeTitleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("stage1_welcome_title")
                )

                Spacer(modifier = Modifier.height(if (isCompactHeight) 6.dp else 10.dp))

                val subtitleText = if (
                    activeProfile?.subtitleMessage?.isNotBlank() == true ||
                    config.subtitleMessage.isNotBlank()
                ) {
                    config.resolvedSubtitle()
                } else {
                    stringResource(R.string.startup_welcome_subtitle)
                }

                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = subtitleFontSize,
                        lineHeight = subtitleFontSize * 1.18f,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.sp
                    ),
                    color = welcomeSubtitleColor,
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
                    imageVector = AutoDeckKiaNavGlyphs.arrowForward(),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Always-visible subtle Skip button in bottom-right for instant access to Home
        val skipCd = stringResource(R.string.startup_skip_cd)
        OutlinedButton(
            onClick = {
                playUiClick()
                onSkipStartup()
            },
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.dp, OemBorderSubtle.copy(alpha = 0.65f)),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = OemNavyDeep.copy(alpha = 0.62f),
                contentColor = OemPureWhite.copy(alpha = 0.92f)
            ),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 18.dp)
                .minimumInteractiveComponentSize()
                .semantics { contentDescription = skipCd }
                .testTag("stage1_skip_startup_button")
        ) {
            Text(
                text = stringResource(R.string.startup_skip_action),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = AutoDeckKiaNavGlyphs.arrowForward(),
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
