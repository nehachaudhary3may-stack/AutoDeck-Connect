package com.example.ui.compass

import android.graphics.Paint
import android.graphics.Typeface
import android.view.Surface
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface as M3Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.compass.CompassAccuracyLevel
import com.example.compass.CompassAvailability
import com.example.compass.CompassMath
import com.example.compass.CompassSensorController
import com.example.compass.CompassUiState
import com.example.system.LocalUiSoundFeedback
import com.example.system.SystemStatusState
import com.example.ui.components.LocalAutoDeckSosTrigger
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.components.OemPanelCard
import com.example.ui.components.OemSosHeaderButton
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Dedicated Live Digital Compass screen for AutoDeck 2.0.
 *
 * - Reads real Android magnetometer / rotation-vector sensors strictly while this screen
 *   is visible and resumed, stopping updates immediately on pause or exit.
 * - Matches AutoDeck's deep-purple automotive design with zero excessive glow.
 * - Handles missing hardware sensors and low magnetic accuracy honestly.
 */
@Composable
fun CompassScreen(
    systemStatus: SystemStatusState,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val sensorController = remember(context, view) {
        CompassSensorController(
            context = context,
            displayRotationProvider = {
                runCatching { view.display?.rotation }.getOrNull() ?: Surface.ROTATION_0
            }
        )
    }

    // Lifecycle-bound sensor registration: starts ONLY on RESUME and stops immediately on PAUSE / dispose
    DisposableEffect(lifecycleOwner, sensorController) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> sensorController.start()
                Lifecycle.Event.ON_PAUSE -> sensorController.stop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            sensorController.start()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            sensorController.stop()
        }
    }

    val compassState by sensorController.state.collectAsStateWithLifecycle()

    CompassScreenContent(
        systemStatus = systemStatus,
        compassState = compassState,
        onBack = onBack,
        modifier = modifier
    )
}

@Composable
fun CompassScreenContent(
    systemStatus: SystemStatusState,
    compassState: CompassUiState,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .testTag("compass_screen")
    ) {
        ThemeDecorativeBackground(palette = palette, intensity = 0.85f)
        val isWideLandscape = maxWidth >= 640.dp && maxWidth > maxHeight
        val isCompactHeight = maxHeight < 460.dp
        val horizontalPad = if (isWideLandscape) 24.dp else 16.dp

        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar with Back Button, Title, Status Pill, and Clock
            CompassHeaderBar(
                systemStatus = systemStatus,
                compassState = compassState,
                horizontalPad = horizontalPad,
                isCompactHeight = isCompactHeight,
                onBack = {
                    playUiClick()
                    onBack()
                }
            )

            OemHorizontalAccentDivider()

            // Main Responsive Body
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(
                        horizontal = horizontalPad,
                        vertical = if (isCompactHeight) 12.dp else 20.dp
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isWideLandscape) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 1040.dp),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(0.52f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularDigitalCompassDial(
                                state = compassState,
                                modifier = Modifier
                                    .fillMaxHeight(if (isCompactHeight) 0.96f else 0.92f)
                                    .aspectRatio(1f)
                            )
                        }

                        CompassTelemetryPanel(
                            state = compassState,
                            isCompact = isCompactHeight,
                            modifier = Modifier
                                .weight(0.48f)
                                .widthIn(max = 440.dp)
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 520.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .fillMaxWidth(0.78f)
                                .aspectRatio(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularDigitalCompassDial(
                                state = compassState,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        CompassTelemetryPanel(
                            state = compassState,
                            isCompact = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompassHeaderBar(
    systemStatus: SystemStatusState,
    compassState: CompassUiState,
    horizontalPad: androidx.compose.ui.unit.Dp,
    isCompactHeight: Boolean,
    onBack: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
            .padding(
                horizontal = horizontalPad,
                vertical = if (isCompactHeight) 8.dp else 12.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("compass_back_button")
        ) {
            Icon(
                imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                contentDescription = stringResource(R.string.cd_back),
                tint = palette.iconPrimary,
                modifier = Modifier.size(26.dp)
            )
        }

        Spacer(modifier = Modifier.width(6.dp))

        Icon(
            imageVector = AutoDeckKiaNavGlyphs.compass(filled = true),
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(24.dp)
        )

        Spacer(modifier = Modifier.width(10.dp))

        Text(
            text = stringResource(R.string.compass_screen_title),
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = if (isCompactHeight) 20.sp else 23.sp
            ),
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        val (pillLabel, pillColor) = when {
            compassState.availability == CompassAvailability.UNAVAILABLE ->
                stringResource(R.string.compass_status_unavailable_badge) to palette.errorCoral
            compassState.needsCalibrationWarning ->
                stringResource(R.string.compass_status_calibrate_badge) to palette.warningAmber
            compassState.hasReading ->
                stringResource(R.string.compass_status_live_badge) to palette.statusGreen
            else ->
                stringResource(R.string.compass_status_checking_badge) to palette.accent
        }

        M3Surface(
            color = pillColor.copy(alpha = 0.14f),
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.dp, pillColor.copy(alpha = 0.45f)),
            modifier = Modifier.testTag("compass_status_badge")
        ) {
            Text(
                text = pillLabel,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = pillColor,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        Text(
            text = systemStatus.formattedTime,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFeatureSettings = "tnum",
                fontWeight = FontWeight.Medium
            ),
            color = palette.textSecondary,
            maxLines = 1
        )

        LocalAutoDeckSosTrigger.current?.let { onSos ->
            Spacer(modifier = Modifier.width(10.dp))
            OemSosHeaderButton(
                onClick = onSos,
                showLabel = true,
                isCompact = true,
                testTag = "compass_sos_button"
            )
        }
    }
}

@Composable
private fun CircularDigitalCompassDial(
    state: CompassUiState,
    modifier: Modifier = Modifier
) {
    // Track continuous unwrapped angle so crossing 359° <-> 0° animates along the shortest path
    var unwrappedNeedleAngle by remember { mutableFloatStateOf(0f) }
    var initializedAngle by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(state.headingDegrees, state.hasReading) {
        if (state.hasReading) {
            if (initializedAngle == 0f) {
                unwrappedNeedleAngle = state.headingDegrees
                initializedAngle = 1f
            } else {
                val currentNorm = CompassMath.normalizeAzimuthDegrees(unwrappedNeedleAngle)
                val delta = CompassMath.shortestAngularDelta(currentNorm, state.headingDegrees)
                unwrappedNeedleAngle += delta
            }
        }
    }

    val animatedNeedleAngle by animateFloatAsState(
        targetValue = unwrappedNeedleAngle,
        animationSpec = spring(
            dampingRatio = 0.86f,
            stiffness = Spring.StiffnessLow
        ),
        label = "compass_needle_rotation"
    )

    val palette = LocalAutoDeckTheme.current
    val dialAlpha = if (state.availability == CompassAvailability.UNAVAILABLE) 0.48f else 1f
    val showLiveNeedle = state.availability == CompassAvailability.AVAILABLE && state.hasReading

    val cardinalPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
    }
    val intercardinalPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
    }

    Canvas(
        modifier = modifier.testTag("compass_dial_canvas")
    ) {
        val diameter = size.minDimension
        val radius = diameter / 2f
        val center = Offset(size.width / 2f, size.height / 2f)

        // 1. Subtle themed dial face
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    palette.panelElevated.copy(alpha = 0.78f * dialAlpha),
                    palette.panelMid.copy(alpha = 0.94f * dialAlpha),
                    palette.backgroundTop.copy(alpha = 0.98f * dialAlpha)
                ),
                center = center,
                radius = radius
            ),
            radius = radius - 2.dp.toPx(),
            center = center
        )

        // 2. Outer precision ring & inner hairline track
        drawCircle(
            color = palette.accent.copy(alpha = 0.42f * dialAlpha),
            radius = radius - 2.dp.toPx(),
            center = center,
            style = Stroke(width = 1.6.dp.toPx())
        )
        drawCircle(
            color = palette.borderSubtle.copy(alpha = 0.35f * dialAlpha),
            radius = radius * 0.66f,
            center = center,
            style = Stroke(width = 1.dp.toPx())
        )

        // 3. Degree tick marks (every 5°, medium every 15°, major every 45°)
        val tickOuterRadius = radius - 8.dp.toPx()
        for (deg in 0 until 360 step 5) {
            val isCardinal = deg % 90 == 0
            val isIntercardinal = deg % 45 == 0 && !isCardinal
            val isMedium = deg % 15 == 0 && !isCardinal && !isIntercardinal

            val tickLen = when {
                isCardinal -> 14.dp.toPx()
                isIntercardinal -> 11.dp.toPx()
                isMedium -> 8.dp.toPx()
                else -> 4.5.dp.toPx()
            }
            val tickStroke = when {
                isCardinal -> 2.2.dp.toPx()
                isIntercardinal -> 1.6.dp.toPx()
                else -> 1.dp.toPx()
            }
            val tickColor = when {
                deg == 0 -> palette.errorCoral.copy(alpha = 0.94f * dialAlpha)
                isCardinal -> palette.textPrimary.copy(alpha = 0.88f * dialAlpha)
                isIntercardinal -> palette.accent.copy(alpha = 0.72f * dialAlpha)
                isMedium -> palette.textSecondary.copy(alpha = 0.50f * dialAlpha)
                else -> palette.textSecondary.copy(alpha = 0.28f * dialAlpha)
            }

            val rad = ((deg - 90) * PI / 180.0)
            val cosA = cos(rad).toFloat()
            val sinA = sin(rad).toFloat()
            val start = Offset(
                center.x + (tickOuterRadius - tickLen) * cosA,
                center.y + (tickOuterRadius - tickLen) * sinA
            )
            val end = Offset(
                center.x + tickOuterRadius * cosA,
                center.y + tickOuterRadius * sinA
            )
            drawLine(
                color = tickColor,
                start = start,
                end = end,
                strokeWidth = tickStroke,
                cap = StrokeCap.Round
            )
        }

        // 4. Cardinal labels (N, E, S, W) + Intermediate labels (NE, SE, SW, NW) when space allows
        val cardinalRadius = radius * 0.74f
        val showIntercardinals = diameter >= 210.dp.toPx()
        val cardinalTextSize = (radius * 0.145f).coerceIn(13.sp.toPx(), 24.sp.toPx())
        val interTextSize = (radius * 0.095f).coerceIn(10.sp.toPx(), 15.sp.toPx())

        cardinalPaint.textSize = cardinalTextSize
        intercardinalPaint.textSize = interTextSize

        val cardinalItems = listOf(0 to "N", 90 to "E", 180 to "S", 270 to "W")
        for ((deg, label) in cardinalItems) {
            val rad = ((deg - 90) * PI / 180.0)
            val tx = center.x + cardinalRadius * cos(rad).toFloat()
            val ty = center.y + cardinalRadius * sin(rad).toFloat() -
                ((cardinalPaint.descent() + cardinalPaint.ascent()) / 2f)
            cardinalPaint.color = if (deg == 0) {
                palette.errorCoral.copy(alpha = dialAlpha).toArgb()
            } else {
                palette.textPrimary.copy(alpha = 0.94f * dialAlpha).toArgb()
            }
            drawContext.canvas.nativeCanvas.drawText(label, tx, ty, cardinalPaint)
        }

        if (showIntercardinals) {
            val interRadius = radius * 0.75f
            val interItems = listOf(45 to "NE", 135 to "SE", 225 to "SW", 315 to "NW")
            intercardinalPaint.color = palette.textSecondary.copy(alpha = 0.80f * dialAlpha).toArgb()
            for ((deg, label) in interItems) {
                val rad = ((deg - 90) * PI / 180.0)
                val tx = center.x + interRadius * cos(rad).toFloat()
                val ty = center.y + interRadius * sin(rad).toFloat() -
                    ((intercardinalPaint.descent() + intercardinalPaint.ascent()) / 2f)
                drawContext.canvas.nativeCanvas.drawText(label, tx, ty, intercardinalPaint)
            }
        }

        // 5. Rotating Instrument Needle (only rendered when genuine live sensor readings exist)
        if (showLiveNeedle) {
            rotate(degrees = animatedNeedleAngle, pivot = center) {
                val needleTipLen = radius * 0.56f
                val needleTailLen = radius * 0.36f
                val needleHalfWidth = (radius * 0.068f).coerceIn(6.dp.toPx(), 12.dp.toPx())

                val northPointer = Path().apply {
                    moveTo(center.x, center.y - needleTipLen)
                    lineTo(center.x + needleHalfWidth, center.y)
                    lineTo(center.x - needleHalfWidth, center.y)
                    close()
                }
                drawPath(
                    path = northPointer,
                    brush = Brush.verticalGradient(
                        colors = listOf(palette.errorCoral, palette.accent),
                        startY = center.y - needleTipLen,
                        endY = center.y
                    )
                )

                val southTail = Path().apply {
                    moveTo(center.x, center.y + needleTailLen)
                    lineTo(center.x + needleHalfWidth * 0.85f, center.y)
                    lineTo(center.x - needleHalfWidth * 0.85f, center.y)
                    close()
                }
                drawPath(
                    path = southTail,
                    color = palette.textSecondary.copy(alpha = 0.38f)
                )
            }
        }

        // 6. Clean Center Pivot Cap
        val capRadius = (radius * 0.085f).coerceIn(8.dp.toPx(), 15.dp.toPx())
        drawCircle(
            color = palette.panelElevated,
            radius = capRadius,
            center = center
        )
        drawCircle(
            color = if (showLiveNeedle) palette.accent else palette.textSecondary.copy(alpha = 0.4f),
            radius = capRadius,
            center = center,
            style = Stroke(width = 2.dp.toPx())
        )
        drawCircle(
            color = if (showLiveNeedle) palette.textPrimary else palette.textSecondary.copy(alpha = 0.35f),
            radius = capRadius * 0.36f,
            center = center
        )
    }
}

@Composable
private fun CompassTelemetryPanel(
    state: CompassUiState,
    isCompact: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    OemPanelCard(
        cornerRadius = 18.dp,
        modifier = modifier.testTag("compass_telemetry_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(palette.panelTop, palette.panelBottom)))
                .padding(horizontal = if (isCompact) 18.dp else 24.dp, vertical = if (isCompact) 16.dp else 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (isCompact) 12.dp else 16.dp)
        ) {
            when {
                state.availability == CompassAvailability.UNAVAILABLE -> {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.compass(filled = false),
                        contentDescription = null,
                        tint = palette.errorCoral,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = stringResource(R.string.compass_sensor_unavailable),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = if (isCompact) 18.sp else 21.sp
                        ),
                        color = palette.textPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("compass_unavailable_message")
                    )
                    Text(
                        text = stringResource(R.string.compass_sensor_unavailable_detail),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                        textAlign = TextAlign.Center
                    )
                }

                !state.hasReading -> {
                    CircularProgressIndicator(
                        color = palette.accent,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        text = stringResource(R.string.compass_waiting_for_sensor),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                        color = palette.textPrimary,
                        textAlign = TextAlign.Center
                    )
                    if (state.sensorSourceLabel.isNotBlank()) {
                        Text(
                            text = state.sensorSourceLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                else -> {
                    Text(
                        text = stringResource(R.string.compass_heading_label),
                        style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.2.sp),
                        color = palette.textSecondary
                    )

                    Text(
                        text = "${state.displayDegrees}°",
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = if (isCompact) 48.sp else 60.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.textPrimary,
                        modifier = Modifier.testTag("compass_heading_degrees")
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = state.directionFullName,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontSize = if (isCompact) 20.sp else 26.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = palette.accent,
                            modifier = Modifier.testTag("compass_direction_label")
                        )

                        M3Surface(
                            color = palette.accentContainer,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f))
                        ) {
                            Text(
                                text = state.directionShortCode,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = palette.textPrimary,
                                modifier = Modifier
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                    .testTag("compass_direction_short_code")
                            )
                        }
                    }

                    if (state.needsCalibrationWarning) {
                        M3Surface(
                            color = palette.warningAmber.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, palette.warningAmber.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("compass_accuracy_warning")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaNavGlyphs.warning(),
                                    contentDescription = null,
                                    tint = palette.warningAmber,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = stringResource(R.string.compass_calibration_warning_title),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = palette.warningAmber
                                    )
                                    Text(
                                        text = stringResource(
                                            if (state.hasMagneticInterference) {
                                                R.string.compass_magnetic_interference_detail
                                            } else {
                                                R.string.compass_calibration_warning_detail
                                            }
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textPrimary.copy(alpha = 0.88f)
                                    )
                                }
                            }
                        }
                    } else {
                        M3Surface(
                            color = palette.panelElevated.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaNavGlyphs.checkCircle(filled = true),
                                    contentDescription = null,
                                    tint = palette.statusGreen,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    val accLabel = when (state.accuracy) {
                                        CompassAccuracyLevel.HIGH -> stringResource(R.string.compass_accuracy_high)
                                        CompassAccuracyLevel.MEDIUM -> stringResource(R.string.compass_accuracy_medium)
                                        else -> stringResource(R.string.compass_accuracy_low)
                                    }
                                    Text(
                                        text = accLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = palette.textPrimary
                                    )
                                    if (state.sensorSourceLabel.isNotBlank()) {
                                        Text(
                                            text = state.sensorSourceLabel,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.textSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
