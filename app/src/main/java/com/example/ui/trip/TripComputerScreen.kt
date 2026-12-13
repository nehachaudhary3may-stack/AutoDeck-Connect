package com.example.ui.trip

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AvTimer
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.GpsNotFixed
import androidx.compose.material.icons.rounded.GpsOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface as M3Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.system.LocalUiSoundFeedback
import com.example.system.SystemStatusState
import com.example.trip.TripComputerController
import com.example.trip.TripComputerMath
import com.example.trip.TripGpsStatus
import com.example.trip.TripTelemetryState
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.components.OemPanelCard
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Live Offline GPS Trip Computer screen for AutoDeck 2.0.
 * Displays real Android LocationManager speed, distance, elapsed driving time,
 * average speed, max speed, altitude, and GPS accuracy while matching AutoDeck's OEM theme.
 */
@Composable
fun TripComputerScreen(
    systemStatus: SystemStatusState,
    onBack: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val controller = remember(context) { TripComputerController(context) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            controller.start()
        } else {
            controller.refreshStatus()
        }
    }

    DisposableEffect(lifecycleOwner, controller) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> controller.start()
                Lifecycle.Event.ON_PAUSE -> controller.stop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            controller.start()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            controller.stop()
        }
    }

    LaunchedEffect(controller) {
        while (isActive) {
            delay(1000L)
            controller.tickElapsed()
        }
    }

    val telemetry by controller.state.collectAsStateWithLifecycle()

    TripComputerScreenContent(
        systemStatus = systemStatus,
        telemetry = telemetry,
        onBack = onBack,
        onToggleTracking = { controller.toggleTracking() },
        onResetTrip = { controller.resetTrip() },
        onRequestLocationPermission = {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        },
        onOpenLocationSettings = onOpenLocationSettings,
        modifier = modifier
    )
}

@Composable
fun TripComputerScreenContent(
    systemStatus: SystemStatusState,
    telemetry: TripTelemetryState,
    onBack: () -> Unit,
    onToggleTracking: () -> Unit,
    onResetTrip: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .testTag("trip_computer_screen")
    ) {
        ThemeDecorativeBackground(palette = palette, intensity = 0.85f)
        val isWideLandscape = maxWidth >= 680.dp && maxWidth > maxHeight
        val isCompactHeight = maxHeight < 460.dp
        val horizontalPad = if (isWideLandscape) 24.dp else 16.dp

        Column(modifier = Modifier.fillMaxSize()) {
            TripHeaderBar(
                systemStatus = systemStatus,
                gpsStatus = telemetry.gpsStatus,
                horizontalPad = horizontalPad,
                isCompactHeight = isCompactHeight,
                onBack = {
                    playUiClick()
                    onBack()
                }
            )

            OemHorizontalAccentDivider(
                modifier = Modifier.padding(horizontal = horizontalPad)
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = horizontalPad, vertical = if (isCompactHeight) 10.dp else 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isWideLandscape) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        SpeedometerCard(
                            telemetry = telemetry,
                            isCompact = isCompactHeight,
                            onRequestLocationPermission = {
                                playUiClick()
                                onRequestLocationPermission()
                            },
                            onOpenLocationSettings = {
                                playUiClick()
                                onOpenLocationSettings()
                            },
                            modifier = Modifier
                                .weight(0.42f)
                                .fillMaxHeight()
                        )

                        TripMetricsColumn(
                            telemetry = telemetry,
                            isCompact = isCompactHeight,
                            onToggleTracking = {
                                playUiClick()
                                onToggleTracking()
                            },
                            onResetTrip = {
                                playUiClick()
                                onResetTrip()
                            },
                            modifier = Modifier
                                .weight(0.58f)
                                .fillMaxHeight()
                        )
                    }
                } else {
                    SpeedometerCard(
                        telemetry = telemetry,
                        isCompact = true,
                        onRequestLocationPermission = {
                            playUiClick()
                            onRequestLocationPermission()
                        },
                        onOpenLocationSettings = {
                            playUiClick()
                            onOpenLocationSettings()
                        },
                        modifier = Modifier
                            .weight(0.46f)
                            .fillMaxWidth()
                    )

                    TripMetricsColumn(
                        telemetry = telemetry,
                        isCompact = true,
                        onToggleTracking = {
                            playUiClick()
                            onToggleTracking()
                        },
                        onResetTrip = {
                            playUiClick()
                            onResetTrip()
                        },
                        modifier = Modifier
                            .weight(0.54f)
                            .fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun TripHeaderBar(
    systemStatus: SystemStatusState,
    gpsStatus: TripGpsStatus,
    horizontalPad: androidx.compose.ui.unit.Dp,
    isCompactHeight: Boolean,
    onBack: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val (statusLabel, statusColor, statusIcon) = when (gpsStatus) {
        TripGpsStatus.LIVE -> Triple(
            stringResource(R.string.trip_status_live),
            Color(0xFF4CD97B),
            Icons.Rounded.GpsFixed
        )
        TripGpsStatus.SEARCHING -> Triple(
            stringResource(R.string.trip_status_searching),
            palette.accent,
            Icons.Rounded.GpsNotFixed
        )
        TripGpsStatus.GPS_DISABLED -> Triple(
            stringResource(R.string.trip_status_disabled),
            Color(0xFFFFB74D),
            Icons.Rounded.GpsOff
        )
        TripGpsStatus.PERMISSION_REQUIRED -> Triple(
            stringResource(R.string.trip_status_permission),
            Color(0xFFFFB74D),
            Icons.Rounded.GpsOff
        )
        TripGpsStatus.GPS_UNAVAILABLE -> Triple(
            stringResource(R.string.trip_status_unavailable),
            Color(0xFFEF9A9A),
            Icons.Rounded.GpsOff
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
            .padding(horizontal = horizontalPad, vertical = if (isCompactHeight) 6.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("trip_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = palette.iconPrimary
                )
            }
            Text(
                text = stringResource(R.string.trip_screen_title),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = if (isCompactHeight) 18.sp else 22.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = palette.textPrimary
            )
            M3Surface(
                shape = RoundedCornerShape(20.dp),
                color = statusColor.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = statusIcon,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = statusColor
                    )
                }
            }
        }

        Text(
            text = systemStatus.formattedTime,
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum"
            ),
            color = palette.textPrimary
        )
    }
}

@Composable
private fun SpeedometerCard(
    telemetry: TripTelemetryState,
    isCompact: Boolean,
    onRequestLocationPermission: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current

    OemPanelCard(
        modifier = modifier.testTag("trip_speedometer_card"),
        cornerRadius = 20.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(if (isCompact) 14.dp else 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "GPS SPEED",
                    style = MaterialTheme.typography.labelLarge.copy(
                        letterSpacing = 1.4.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = palette.textSecondary
                )
                telemetry.accuracyMeters?.let { acc ->
                    Text(
                        text = "±${acc.roundToInt()} m",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val speedDisplay = if (telemetry.hasGpsFix) {
                    telemetry.currentSpeedKmh.roundToInt().toString()
                } else {
                    "--"
                }
                Text(
                    text = speedDisplay,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = if (isCompact) 64.sp else 92.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (telemetry.hasGpsFix) palette.textPrimary else palette.textSecondary,
                    modifier = Modifier.testTag("trip_speed_value")
                )
                Text(
                    text = stringResource(R.string.trip_speed_unit),
                    style = MaterialTheme.typography.titleMedium.copy(
                        letterSpacing = 1.2.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = palette.accent
                )
            }

            when (telemetry.gpsStatus) {
                TripGpsStatus.PERMISSION_REQUIRED -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.trip_permission_detail),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Button(
                            onClick = onRequestLocationPermission,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.onAccent
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("trip_grant_location_button")
                        ) {
                            Text(text = stringResource(R.string.trip_grant_location))
                        }
                    }
                }
                TripGpsStatus.GPS_DISABLED -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.trip_gps_disabled_detail),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        OutlinedButton(
                            onClick = onOpenLocationSettings,
                            border = BorderStroke(1.dp, palette.accent),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("trip_location_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.trip_open_location_settings),
                                color = palette.accent
                            )
                        }
                    }
                }
                TripGpsStatus.GPS_UNAVAILABLE -> {
                    Text(
                        text = stringResource(R.string.trip_gps_unavailable_detail),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TripGpsStatus.SEARCHING -> {
                    Text(
                        text = stringResource(R.string.trip_gps_searching_detail),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TripGpsStatus.LIVE -> {
                    val altText = telemetry.altitudeMeters?.let {
                        "${stringResource(R.string.trip_altitude_label)}: ${it.roundToInt()} m"
                    } ?: stringResource(R.string.trip_status_live)
                    Text(
                        text = altText,
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun TripMetricsColumn(
    telemetry: TripTelemetryState,
    isCompact: Boolean,
    onToggleTracking: () -> Unit,
    onResetTrip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val gap = if (isCompact) 10.dp else 14.dp

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            TripMetricTile(
                icon = Icons.Rounded.Route,
                label = stringResource(R.string.trip_distance_label),
                value = String.format(Locale.US, "%.2f km", telemetry.distanceKm),
                isCompact = isCompact,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            TripMetricTile(
                icon = Icons.Rounded.AvTimer,
                label = stringResource(R.string.trip_duration_label),
                value = TripComputerMath.formatDurationHms(telemetry.elapsedMs),
                isCompact = isCompact,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            TripMetricTile(
                icon = Icons.Rounded.Speed,
                label = stringResource(R.string.trip_avg_speed_label),
                value = "${telemetry.averageSpeedKmh.roundToInt()} km/h",
                isCompact = isCompact,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            TripMetricTile(
                icon = Icons.Rounded.TrendingUp,
                label = stringResource(R.string.trip_max_speed_label),
                value = "${telemetry.maxSpeedKmh.roundToInt()} km/h",
                isCompact = isCompact,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap)
        ) {
            Button(
                onClick = onToggleTracking,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .testTag("trip_toggle_tracking_button")
            ) {
                Icon(
                    imageVector = if (telemetry.isTracking) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(
                        if (telemetry.isTracking) R.string.trip_action_pause else R.string.trip_action_resume
                    ),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                )
            }

            OutlinedButton(
                onClick = onResetTrip,
                border = BorderStroke(1.dp, palette.borderSubtle),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .testTag("trip_reset_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = null,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.trip_action_reset),
                    color = palette.textPrimary,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                )
            }
        }
    }
}

@Composable
private fun TripMetricTile(
    icon: ImageVector,
    label: String,
    value: String,
    isCompact: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current

    OemPanelCard(
        modifier = modifier,
        cornerRadius = 18.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(if (isCompact) 12.dp else 18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(if (isCompact) 18.dp else 22.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = if (isCompact) 12.sp else 14.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = if (isCompact) 22.sp else 30.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
