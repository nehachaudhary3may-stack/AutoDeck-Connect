package com.example.ui.ambient

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import android.app.Activity
import android.view.WindowManager
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.system.LocalUiSoundFeedback
import com.example.system.SystemStatusState
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.PlusJakartaSansFamily
import com.example.ui.theme.ThemeDecorativeBackground
import com.example.ui.widgets.ClockGalleryConfig
import com.example.ui.widgets.ClockGalleryFace
import com.example.widgets.WidgetWeatherSnapshot
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

/**
 * AutoDeck 2.0 Dynamic Clock Screensaver:
 * - Large digital clock with automotive tabular numerals (PlusJakartaSans)
 * - Live Date & Day + optional ticking seconds pulse/sweep
 * - Smooth fade-in/out & style crossfades + subtle ambient breathing halo
 * - AutoDeck & Hyundai branding with optional vehicle label
 * - Customizable 4 clock styles + Dark and Warm Beige screensaver themes
 * - Tap-to-exit (configurable) alongside dedicated top-right Return button & Voice mic
 */
@Composable
fun AmbientModeOverlay(
    systemStatus: SystemStatusState,
    onBackToHome: () -> Unit,
    voiceCommandsEnabled: Boolean = false,
    onVoiceMicClick: () -> Unit = {},
    clockStyle: DynamicClockStyle = DynamicClockStyle.HYUNDAI_HORIZON,
    themeMode: ScreensaverThemeMode = ScreensaverThemeMode.AUTO_FOLLOW,
    tapToExitEnabled: Boolean = true,
    showSeconds: Boolean = true,
    vehicleLabel: String = "",
    onSelectClockStyle: (DynamicClockStyle) -> Unit = {},
    onToggleThemeMode: () -> Unit = {},
    modifier: Modifier = Modifier,
    clockGalleryConfig: ClockGalleryConfig? = null,
    weatherSnapshot: WidgetWeatherSnapshot = WidgetWeatherSnapshot(),
    studioConfig: ScreensaverStudioConfig? = null,
    onOpenScreensaverStudio: (() -> Unit)? = null,
    onSelectClockDesign: ((AutoDeckClockDesign) -> Unit)? = null
) {
    BackHandler(onBack = onBackToHome)

    val appPalette = LocalAutoDeckTheme.current
    val effectiveClockStyle = studioConfig?.digitalClockStyle ?: clockStyle
    val effectiveThemeMode = studioConfig?.appearanceMode?.toLegacyThemeMode() ?: themeMode
    val effectiveTapToExit = studioConfig?.tapToExitEnabled ?: tapToExitEnabled
    val effectiveShowSeconds = studioConfig?.showSeconds ?: showSeconds
    val effectiveShowDate = studioConfig?.showDate ?: true
    val effectiveVisualMode = studioConfig?.visualMode ?: ScreensaverVisualMode.CLASSIC_DIGITAL
    val effectiveBurnInShift = studioConfig?.enableSubtleBurnInShift ?: false

    val ssPalette = remember(studioConfig, effectiveThemeMode, appPalette) {
        studioConfig?.resolveThemePalette(appPalette)
            ?: DynamicClockThemeResolver.resolvePalette(effectiveThemeMode, appPalette)
    }
    val playUiClick = LocalUiSoundFeedback.current
    val rootInteraction = remember { MutableInteractionSource() }

    // Respect Android screen timeout unless the user explicitly enables Keep Screen Awake
    val localView = LocalView.current
    val keepAwake = studioConfig?.keepScreenAwakeInScreensaver == true
    DisposableEffect(keepAwake, localView) {
        val activity = localView.context as? Activity
        if (keepAwake && activity != null) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            if (keepAwake && activity != null) {
                activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    // Live seconds ticker when seconds readout/ring is active
    var currentSecond by remember { mutableIntStateOf(LocalTime.now().second) }
    var minuteShiftStep by remember { mutableIntStateOf(0) }
    LaunchedEffect(effectiveShowSeconds, effectiveClockStyle, effectiveBurnInShift) {
        var tick = 0
        while (isActive) {
            currentSecond = LocalTime.now().second
            if (effectiveBurnInShift && tick > 0 && tick % 60 == 0) {
                minuteShiftStep = (minuteShiftStep + 1) % 8
            }
            tick++
            delay(1000L)
        }
    }
    val burnInOffsetX = if (effectiveBurnInShift) {
        listOf(0, 4, 6, 4, 0, -4, -6, -4)[minuteShiftStep].dp
    } else 0.dp
    val burnInOffsetY = if (effectiveBurnInShift) {
        listOf(0, -3, 0, 3, 4, 3, 0, -3)[minuteShiftStep].dp
    } else 0.dp

    // Subtle automotive ambient animations
    val infiniteTransition = rememberInfiniteTransition(label = "dynamic_clock_ambient")
    val haloBreath by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_breath"
    )
    val driftPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 28000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "chrono_drift"
    )
    val colonAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.55f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "colon_pulse"
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(ssPalette.bgTop, ssPalette.bgBottom))
            )
            .clickable(
                interactionSource = rootInteraction,
                indication = if (effectiveTapToExit) ripple(color = ssPalette.accent.copy(alpha = 0.16f)) else null,
                onClick = {
                    if (effectiveTapToExit) {
                        playUiClick()
                        onBackToHome()
                    }
                }
            )
            .testTag("ambient_mode_overlay")
    ) {
        // Theme-aware backdrop artwork (Studio-backed when configured)
        if (studioConfig != null) {
            ScreensaverBackdropLayer(
                studioConfig = studioConfig,
                ssPalette = ssPalette,
                appPalette = appPalette
            )
        } else if (ssPalette.mode == ResolvedScreensaverTheme.DARK) {
            if (effectiveClockStyle != DynamicClockStyle.OLED_MINIMAL) {
                Image(
                    painter = painterResource(id = R.drawable.img_ambient_earth_bg_1796554455463),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(0.76f)
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                ssPalette.bgTop.copy(alpha = if (effectiveClockStyle == DynamicClockStyle.OLED_MINIMAL) 0.96f else 0.52f),
                                ssPalette.bgBottom.copy(alpha = if (effectiveClockStyle == DynamicClockStyle.OLED_MINIMAL) 0.98f else 0.68f)
                            )
                        )
                    )
            )
            if (effectiveClockStyle == DynamicClockStyle.HYUNDAI_HORIZON) {
                ThemeDecorativeBackground(palette = appPalette, intensity = 0.45f)
            }
        } else {
            // Warm Beige automotive cabin theme
            Image(
                painter = painterResource(id = R.drawable.ambient_golden_wave_bg),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.16f)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                ssPalette.accentGlow,
                                Color.Transparent
                            )
                        )
                    )
            )
        }

        // Subtle breathing ambient halo canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            val baseRadius = size.minDimension * 0.42f * haloBreath
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ssPalette.accentGlow,
                        ssPalette.accentGlow.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.52f),
                    radius = baseRadius
                ),
                radius = baseRadius,
                center = Offset(size.width * 0.5f, size.height * 0.52f)
            )
        }

        val h = maxHeight
        val w = maxWidth
        val isCompactHeight = h < 440.dp
        val isWide = w >= 720.dp
        val logoHeight = (h * 0.145f).coerceIn(48.dp, 98.dp)
        val dateFontSize = (h.value * 0.048f).coerceIn(18f, 30f).sp
        val clockFontSize = (h.value * 0.155f).coerceIn(54f, 114f).sp
        val sloganFontSize = (h.value * 0.036f).coerceIn(15f, 24f).sp

        val textShadow = remember(ssPalette.mode) {
            if (ssPalette.mode == ResolvedScreensaverTheme.DARK) {
                Shadow(
                    color = Color.Black.copy(alpha = 0.65f),
                    offset = Offset(0f, 3f),
                    blurRadius = 12f
                )
            } else {
                Shadow(
                    color = Color(0xFF4A3820).copy(alpha = 0.16f),
                    offset = Offset(0f, 2f),
                    blurRadius = 8f
                )
            }
        }

        // Upper-left AutoDeck 2.0 + Vehicle Pill
        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(
                    start = if (isCompactHeight) 20.dp else 32.dp,
                    top = if (isCompactHeight) 16.dp else 26.dp
                )
                .testTag("ambient_autodeck_brand"),
            shape = RoundedCornerShape(20.dp),
            color = ssPalette.badgeBg,
            border = BorderStroke(1.dp, ssPalette.cardBorder)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(ssPalette.accent)
                )
                Text(
                    text = if (vehicleLabel.isNotBlank()) {
                        "${stringResource(R.string.ambient_autodeck_brand)} • $vehicleLabel"
                    } else {
                        stringResource(R.string.ambient_autodeck_brand)
                    },
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = PlusJakartaSansFamily,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.4.sp
                    ),
                    color = ssPalette.badgeText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Main Animated Clock Stage
        val useGalleryFace = clockGalleryConfig != null &&
            (studioConfig?.useClockGalleryFace ?: clockGalleryConfig.displayTargets.useAsScreensaver)
        val stageShiftModifier = Modifier.offset(x = burnInOffsetX, y = burnInOffsetY)

        if (useGalleryFace && clockGalleryConfig != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(stageShiftModifier)
                    .padding(horizontal = if (isWide) 64.dp else 28.dp, vertical = if (isCompactHeight) 56.dp else 72.dp),
                contentAlignment = Alignment.Center
            ) {
                ClockGalleryFace(
                    config = clockGalleryConfig,
                    weatherSnapshot = weatherSnapshot,
                    heroLayout = true,
                    screensaverMode = true,
                    enableSmoothSweep = true,
                    overrideDateText = if (effectiveShowDate) systemStatus.formattedDate.takeIf { it.isNotBlank() } else null
                )
            }
        } else if (studioConfig?.clockCollectionEnabled == true) {
            val activeAppearance = remember(studioConfig, appPalette) {
                studioConfig.resolveClockAppearance(appPalette)
            }
            val nowTime = remember(currentSecond, systemStatus.formattedTime) { LocalTime.now() }
            val nowDate = remember(currentSecond, systemStatus.formattedDate) { LocalDate.now() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(stageShiftModifier)
                    .padding(horizontal = if (isWide) 64.dp else 28.dp, vertical = if (isCompactHeight) 52.dp else 68.dp),
                contentAlignment = Alignment.Center
            ) {
                AutoDeckClockFace(
                    design = studioConfig.defaultClockDesign,
                    appearancePalette = activeAppearance.toPalette(),
                    time = nowTime,
                    date = nowDate,
                    timeFormat = studioConfig.clockTimeFormat,
                    showSeconds = effectiveShowSeconds,
                    showDate = effectiveShowDate,
                    showNumerals = studioConfig.analogShowNumerals,
                    isHero = true
                )
            }
        } else when (effectiveVisualMode) {
            ScreensaverVisualMode.ANALOG_CLOCK -> AnalogScreensaverClock(
                systemStatus = systemStatus,
                ssPalette = ssPalette,
                currentSecond = currentSecond,
                showSeconds = effectiveShowSeconds,
                showDate = effectiveShowDate,
                showNumerals = studioConfig?.analogShowNumerals ?: true,
                dialSize = (h * 0.56f).coerceIn(190.dp, 360.dp),
                tapToExitEnabled = effectiveTapToExit,
                modifier = stageShiftModifier
            )

            ScreensaverVisualMode.MINIMALIST_CLOCK -> MinimalistScreensaverClock(
                systemStatus = systemStatus,
                ssPalette = ssPalette,
                currentSecond = currentSecond,
                showSeconds = effectiveShowSeconds,
                showDate = effectiveShowDate,
                clockFontSp = (h.value * 0.19f).coerceIn(60f, 134f),
                tapToExitEnabled = effectiveTapToExit,
                modifier = stageShiftModifier
            )

            ScreensaverVisualMode.PHOTO_SHOWCASE -> PhotoScreensaverLayout(
                systemStatus = systemStatus,
                ssPalette = ssPalette,
                currentSecond = currentSecond,
                showSeconds = effectiveShowSeconds,
                showDate = effectiveShowDate,
                showClockOverlay = studioConfig?.photoClockOverlay ?: true,
                vehicleLabel = vehicleLabel,
                tapToExitEnabled = effectiveTapToExit,
                modifier = stageShiftModifier
            )

            ScreensaverVisualMode.CLASSIC_DIGITAL -> AnimatedContent(
                targetState = effectiveClockStyle,
                transitionSpec = {
                    fadeIn(animationSpec = tween(280)) togetherWith fadeOut(animationSpec = tween(220))
                },
                label = "clock_style_transition",
                modifier = Modifier
                    .fillMaxSize()
                    .then(stageShiftModifier)
                    .padding(horizontal = if (isWide) 48.dp else 24.dp)
            ) { activeStyle ->
                when (activeStyle) {
                    DynamicClockStyle.HYUNDAI_HORIZON -> HorizonClockLayout(
                        systemStatus = systemStatus,
                        ssPalette = ssPalette,
                        logoHeight = logoHeight,
                        dateFontSize = dateFontSize,
                        clockFontSize = clockFontSize,
                        sloganFontSize = sloganFontSize,
                        textShadow = textShadow,
                        showSeconds = effectiveShowSeconds,
                        currentSecond = currentSecond,
                        colonAlpha = colonAlpha,
                        topPad = (h * 0.085f).coerceIn(24.dp, 54.dp),
                        tapToExitEnabled = effectiveTapToExit
                    )

                    DynamicClockStyle.CHRONO_PRECISION -> ChronoPrecisionClockLayout(
                        systemStatus = systemStatus,
                        ssPalette = ssPalette,
                        logoHeight = logoHeight,
                        dateFontSize = dateFontSize,
                        clockFontSize = clockFontSize,
                        sloganFontSize = sloganFontSize,
                        textShadow = textShadow,
                        showSeconds = effectiveShowSeconds,
                        currentSecond = currentSecond,
                        driftPhase = driftPhase,
                        tapToExitEnabled = effectiveTapToExit
                    )

                    DynamicClockStyle.OLED_MINIMAL -> MinimalCockpitClockLayout(
                        systemStatus = systemStatus,
                        ssPalette = ssPalette,
                        logoHeight = logoHeight,
                        dateFontSize = dateFontSize,
                        clockFontSize = clockFontSize,
                        sloganFontSize = sloganFontSize,
                        textShadow = textShadow,
                        showSeconds = effectiveShowSeconds,
                        currentSecond = currentSecond,
                        tapToExitEnabled = effectiveTapToExit
                    )

                    DynamicClockStyle.SPLIT_CABIN -> SplitCabinClockLayout(
                        systemStatus = systemStatus,
                        ssPalette = ssPalette,
                        logoHeight = logoHeight,
                        dateFontSize = dateFontSize,
                        clockFontSize = clockFontSize,
                        sloganFontSize = sloganFontSize,
                        textShadow = textShadow,
                        showSeconds = effectiveShowSeconds,
                        currentSecond = currentSecond,
                        vehicleLabel = vehicleLabel,
                        tapToExitEnabled = effectiveTapToExit
                    )
                }
            }
        }

        // Upper-right circular Return button (preserved testTag + haptic scale)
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
                .background(ssPalette.backButtonBg)
                .semantics { contentDescription = backCd }
                .clickable(
                    interactionSource = backInteraction,
                    indication = ripple(color = ssPalette.accent.copy(alpha = 0.25f)),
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
                color = ssPalette.backButtonIcon,
                modifier = Modifier.size(if (isCompactHeight) 24.dp else 28.dp)
            )
        }

        // Bottom-left Voice Mic button (preserved when voice commands enabled)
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
                    .background(ssPalette.badgeBg)
                    .border(BorderStroke(1.dp, ssPalette.cardBorder), CircleShape)
                    .clickable(
                        interactionSource = micInteraction,
                        indication = ripple(color = ssPalette.accent.copy(alpha = 0.30f)),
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
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.mic(),
                    contentDescription = stringResource(R.string.cd_voice_mic_button),
                    tint = ssPalette.badgeText,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        // Bottom-right unobtrusive quick controls for Clock Style & Dark/Beige Theme
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 24.dp, bottom = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = {
                    playUiClick()
                    if (studioConfig?.clockCollectionEnabled == true && onSelectClockDesign != null) {
                        val all = AutoDeckClockDesign.entries
                        val next = all[(all.indexOf(studioConfig.defaultClockDesign) + 1) % all.size]
                        onSelectClockDesign(next)
                    } else {
                        val all = DynamicClockStyle.entries
                        val next = all[(all.indexOf(clockStyle) + 1) % all.size]
                        onSelectClockStyle(next)
                    }
                },
                shape = RoundedCornerShape(22.dp),
                color = ssPalette.badgeBg,
                border = BorderStroke(1.dp, ssPalette.cardBorder),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("ambient_style_cycle_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.clock(),
                        contentDescription = stringResource(R.string.cd_screensaver_cycle_style),
                        tint = ssPalette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (studioConfig?.clockCollectionEnabled == true) {
                            studioConfig.defaultClockDesign.shortLabel
                        } else {
                            clockStyle.displayName
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = ssPalette.badgeText,
                        maxLines = 1
                    )
                }
            }

            Surface(
                onClick = {
                    playUiClick()
                    onToggleThemeMode()
                },
                shape = RoundedCornerShape(22.dp),
                color = ssPalette.badgeBg,
                border = BorderStroke(1.dp, ssPalette.cardBorder),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("ambient_theme_toggle_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.palette(),
                        contentDescription = stringResource(R.string.cd_screensaver_toggle_theme),
                        tint = ssPalette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (ssPalette.mode == ResolvedScreensaverTheme.BEIGE) {
                            stringResource(R.string.screensaver_theme_beige_short)
                        } else {
                            stringResource(R.string.screensaver_theme_dark_short)
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = ssPalette.badgeText,
                        maxLines = 1
                    )
                }
            }

            if (onOpenScreensaverStudio != null) {
                Surface(
                    onClick = {
                        playUiClick()
                        onOpenScreensaverStudio()
                    },
                    shape = RoundedCornerShape(22.dp),
                    color = ssPalette.badgeBg,
                    border = BorderStroke(1.dp, ssPalette.cardBorder),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("ambient_open_studio_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.tune(),
                            contentDescription = stringResource(R.string.screensaver_studio_title),
                            tint = ssPalette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Studio",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = ssPalette.badgeText,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HorizonClockLayout(
    systemStatus: SystemStatusState,
    ssPalette: ScreensaverThemePalette,
    logoHeight: Dp,
    dateFontSize: TextUnit,
    clockFontSize: TextUnit,
    sloganFontSize: TextUnit,
    textShadow: Shadow,
    showSeconds: Boolean,
    currentSecond: Int,
    colonAlpha: Float,
    topPad: Dp,
    tapToExitEnabled: Boolean
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Spacer(modifier = Modifier.height(topPad * 0.45f))

        Image(
            painter = painterResource(id = R.drawable.ambient_hyundai_logo),
            contentDescription = stringResource(R.string.cd_ambient_logo),
            contentScale = ContentScale.Fit,
            colorFilter = if (ssPalette.useLightLogoTint) null else ColorFilter.tint(ssPalette.clockColor),
            modifier = Modifier
                .height(logoHeight)
                .fillMaxWidth(0.30f)
                .testTag("ambient_hyundai_logo")
        )

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = systemStatus.formattedDate,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontFamily = PlusJakartaSansFamily,
                fontSize = dateFontSize,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.6.sp,
                shadow = textShadow
            ),
            color = ssPalette.secondaryText,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("ambient_date_text")
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = systemStatus.formattedTime,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFamily = PlusJakartaSansFamily,
                    fontSize = clockFontSize,
                    lineHeight = clockFontSize * 1.04f,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-1).sp,
                    fontFeatureSettings = "tnum",
                    shadow = textShadow
                ),
                color = ssPalette.clockColor,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .alpha(if (showSeconds) (0.94f + 0.06f * colonAlpha) else 1f)
                    .testTag("ambient_clock_text")
            )
            if (showSeconds) {
                Text(
                    text = String.format(Locale.US, ":%02d", currentSecond),
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontFamily = PlusJakartaSansFamily,
                        fontSize = (clockFontSize.value * 0.34f).sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                        shadow = textShadow
                    ),
                    color = ssPalette.accent,
                    modifier = Modifier.padding(start = 6.dp, bottom = 14.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = stringResource(R.string.home_slogan),
            style = MaterialTheme.typography.headlineSmall.copy(
                fontFamily = PlusJakartaSansFamily,
                fontSize = sloganFontSize,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.5.sp,
                shadow = textShadow
            ),
            color = ssPalette.secondaryText,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("ambient_slogan_text")
        )

        TapToExitCaption(
            tapToExitEnabled = tapToExitEnabled,
            color = ssPalette.secondaryText.copy(alpha = 0.72f)
        )
    }
}

@Composable
private fun ChronoPrecisionClockLayout(
    systemStatus: SystemStatusState,
    ssPalette: ScreensaverThemePalette,
    logoHeight: Dp,
    dateFontSize: TextUnit,
    clockFontSize: TextUnit,
    sloganFontSize: TextUnit,
    textShadow: Shadow,
    showSeconds: Boolean,
    currentSecond: Int,
    driftPhase: Float,
    tapToExitEnabled: Boolean
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        // Precision automotive chronograph outer arc
        Canvas(
            modifier = Modifier
                .fillMaxSize(0.78f)
        ) {
            val diameter = size.minDimension.coerceAtLeast(180f)
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)

            drawArc(
                color = ssPalette.cardBorder.copy(alpha = 0.35f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = 3.dp.toPx())
            )
            val sweep = if (showSeconds) ((currentSecond / 60f) * 360f).coerceAtLeast(12f) else 240f
            val start = if (showSeconds) -90f else (-90f + driftPhase)
            drawArc(
                color = ssPalette.accent,
                startAngle = start,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.ambient_hyundai_logo),
                contentDescription = stringResource(R.string.cd_ambient_logo),
                contentScale = ContentScale.Fit,
                colorFilter = if (ssPalette.useLightLogoTint) null else ColorFilter.tint(ssPalette.clockColor),
                modifier = Modifier
                    .height((logoHeight * 0.78f).coerceAtLeast(38.dp))
                    .fillMaxWidth(0.22f)
                    .testTag("ambient_hyundai_logo")
            )
            Text(
                text = systemStatus.formattedTime,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFamily = PlusJakartaSansFamily,
                    fontSize = (clockFontSize.value * 0.94f).sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum",
                    shadow = textShadow
                ),
                color = ssPalette.clockColor,
                maxLines = 1,
                modifier = Modifier.testTag("ambient_clock_text")
            )
            if (showSeconds) {
                Text(
                    text = String.format(Locale.US, "%02d SEC", currentSecond),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = PlusJakartaSansFamily,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = ssPalette.accent
                )
            }
            Text(
                text = systemStatus.formattedDate,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = PlusJakartaSansFamily,
                    fontSize = dateFontSize,
                    fontWeight = FontWeight.Medium
                ),
                color = ssPalette.secondaryText,
                modifier = Modifier.testTag("ambient_date_text")
            )
            Text(
                text = stringResource(R.string.home_slogan),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = PlusJakartaSansFamily,
                    fontSize = (sloganFontSize.value * 0.88f).sp
                ),
                color = ssPalette.secondaryText.copy(alpha = 0.84f),
                modifier = Modifier.testTag("ambient_slogan_text")
            )
            TapToExitCaption(
                tapToExitEnabled = tapToExitEnabled,
                color = ssPalette.secondaryText.copy(alpha = 0.65f)
            )
        }
    }
}

@Composable
private fun MinimalCockpitClockLayout(
    systemStatus: SystemStatusState,
    ssPalette: ScreensaverThemePalette,
    logoHeight: Dp,
    dateFontSize: TextUnit,
    clockFontSize: TextUnit,
    sloganFontSize: TextUnit,
    textShadow: Shadow,
    showSeconds: Boolean,
    currentSecond: Int,
    tapToExitEnabled: Boolean
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.ambient_hyundai_logo),
            contentDescription = stringResource(R.string.cd_ambient_logo),
            contentScale = ContentScale.Fit,
            colorFilter = if (ssPalette.useLightLogoTint) null else ColorFilter.tint(ssPalette.clockColor),
            modifier = Modifier
                .height((logoHeight * 0.72f).coerceAtLeast(36.dp))
                .fillMaxWidth(0.20f)
                .alpha(0.85f)
                .testTag("ambient_hyundai_logo")
        )
        Spacer(modifier = Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = systemStatus.formattedTime,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFamily = PlusJakartaSansFamily,
                    fontSize = (clockFontSize.value * 1.08f).sp,
                    fontWeight = FontWeight.Light,
                    letterSpacing = 1.sp,
                    fontFeatureSettings = "tnum",
                    shadow = textShadow
                ),
                color = ssPalette.clockColor,
                maxLines = 1,
                modifier = Modifier.testTag("ambient_clock_text")
            )
            if (showSeconds) {
                Text(
                    text = String.format(Locale.US, " %02d", currentSecond),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = PlusJakartaSansFamily,
                        fontWeight = FontWeight.Light,
                        fontFeatureSettings = "tnum"
                    ),
                    color = ssPalette.accent,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = systemStatus.formattedDate,
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = PlusJakartaSansFamily,
                fontSize = dateFontSize,
                fontWeight = FontWeight.Normal
            ),
            color = ssPalette.secondaryText,
            modifier = Modifier.testTag("ambient_date_text")
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.home_slogan),
            style = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = PlusJakartaSansFamily,
                fontSize = (sloganFontSize.value * 0.85f).sp
            ),
            color = ssPalette.secondaryText.copy(alpha = 0.72f),
            modifier = Modifier.testTag("ambient_slogan_text")
        )
        TapToExitCaption(
            tapToExitEnabled = tapToExitEnabled,
            color = ssPalette.secondaryText.copy(alpha = 0.58f)
        )
    }
}

@Composable
private fun SplitCabinClockLayout(
    systemStatus: SystemStatusState,
    ssPalette: ScreensaverThemePalette,
    logoHeight: Dp,
    dateFontSize: TextUnit,
    clockFontSize: TextUnit,
    sloganFontSize: TextUnit,
    textShadow: Shadow,
    showSeconds: Boolean,
    currentSecond: Int,
    vehicleLabel: String,
    tapToExitEnabled: Boolean
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = ssPalette.cardSurface,
            border = BorderStroke(1.2.dp, ssPalette.cardBorder),
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .padding(vertical = 24.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp, vertical = 28.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1.2f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = systemStatus.formattedTime,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontFamily = PlusJakartaSansFamily,
                                fontSize = (clockFontSize.value * 0.96f).sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                                shadow = textShadow
                            ),
                            color = ssPalette.clockColor,
                            maxLines = 1,
                            modifier = Modifier.testTag("ambient_clock_text")
                        )
                        if (showSeconds) {
                            Text(
                                text = String.format(Locale.US, ":%02d", currentSecond),
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = PlusJakartaSansFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = ssPalette.accent,
                                modifier = Modifier.padding(start = 6.dp, bottom = 12.dp)
                            )
                        }
                    }
                    TapToExitCaption(
                        tapToExitEnabled = tapToExitEnabled,
                        color = ssPalette.secondaryText.copy(alpha = 0.72f)
                    )
                }

                Spacer(modifier = Modifier.width(20.dp))

                Column(
                    modifier = Modifier.weight(0.9f),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ambient_hyundai_logo),
                        contentDescription = stringResource(R.string.cd_ambient_logo),
                        contentScale = ContentScale.Fit,
                        colorFilter = if (ssPalette.useLightLogoTint) null else ColorFilter.tint(ssPalette.clockColor),
                        modifier = Modifier
                            .height((logoHeight * 0.78f).coerceAtLeast(38.dp))
                            .testTag("ambient_hyundai_logo")
                    )
                    Text(
                        text = systemStatus.formattedDate,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = PlusJakartaSansFamily,
                            fontSize = dateFontSize,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = ssPalette.clockColor,
                        textAlign = TextAlign.End,
                        modifier = Modifier.testTag("ambient_date_text")
                    )
                    Text(
                        text = vehicleLabel.ifBlank { stringResource(R.string.home_slogan) },
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = PlusJakartaSansFamily,
                            fontSize = (sloganFontSize.value * 0.88f).sp
                        ),
                        color = ssPalette.secondaryText,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("ambient_slogan_text")
                    )
                }
            }
        }
    }
}

@Composable
private fun TapToExitCaption(
    tapToExitEnabled: Boolean,
    color: Color
) {
    if (!tapToExitEnabled) return
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = stringResource(R.string.ambient_tap_to_exit_hint),
        style = MaterialTheme.typography.labelMedium.copy(
            fontFamily = PlusJakartaSansFamily,
            letterSpacing = 0.6.sp
        ),
        color = color
    )
}

/**
 * Crisp curved return arrow matching the top-right circular Back button.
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
