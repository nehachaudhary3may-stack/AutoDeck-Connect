package com.example.ui.passenger

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.launcher.InstalledApp
import com.example.menu.PassengerModeConfig
import com.example.menu.PassengerSafetyPolicy
import com.example.menu.PassengerShortcutId
import com.example.menu.PassengerVideoAccessStatus
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.video.DrivingSafetyState
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PassengerModeScreen(
    config: PassengerModeConfig,
    drivingSafety: DrivingSafetyState,
    media: PassengerMediaDisplayState,
    essentialAlertHeadline: String?,
    installedApps: List<InstalledApp>,
    onExitPassengerMode: () -> Unit,
    onSaveConfig: (PassengerModeConfig) -> Unit,
    onOpenShortcut: (PassengerShortcutId) -> Unit,
    onLaunchInstalledApp: (InstalledApp) -> Unit,
    onOpenVehicleCare: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaPrevious: () -> Unit,
    onMediaNext: () -> Unit,
    onVolumeDown: () -> Unit,
    onVolumeUp: () -> Unit,
    onToggleMute: () -> Unit,
    onShowMessage: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    BackHandler(onBack = onExitPassengerMode)

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMs = System.currentTimeMillis()
            delay(30_000L)
        }
    }
    val timeLabel = remember(nowMs / 60_000L) {
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(nowMs))
    }
    val dateLabel = remember(nowMs / 60_000L) {
        SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date(nowMs))
    }

    var showCustomizeDialog by remember { mutableStateOf(false) }

    val videoAccess = remember(drivingSafety) {
        PassengerSafetyPolicy.evaluateVideoAccess(drivingSafety)
    }
    val enabledShortcuts = remember(config) { config.enabledShortcuts() }
    val selectedApps = remember(config.allowedAppPackages, installedApps) {
        installedApps.filter { it.packageName in config.allowedAppPackages }
            .sortedBy { it.label.lowercase() }
    }

    val topInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout)
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .windowInsetsPadding(topInsets)
            .navigationBarsPadding()
            .testTag("passenger_mode_screen")
    ) {
        // Header with prominent one-tap Exit button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.passenger_mode_title),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.passenger_mode_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    showCustomizeDialog = true
                },
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("passenger_customize_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.edit(),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.passenger_mode_customize), maxLines = 1)
            }

            Button(
                onClick = {
                    playUiClick()
                    onExitPassengerMode()
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("passenger_exit_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.close(),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.passenger_mode_exit),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }

        HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.65f))

        // Driver-facing awareness strip (always accessible)
        if (config.showClockAndDate || config.showSpeedAndMovement || config.showEssentialAlerts || config.showNavigationQuickLink) {
            Box(modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
                DriverAwarenessStrip(
                    config = config,
                    timeLabel = timeLabel,
                    dateLabel = dateLabel,
                    drivingSafety = drivingSafety,
                    essentialAlertHeadline = essentialAlertHeadline,
                    onOpenMaps = { onOpenShortcut(PassengerShortcutId.MAPS) },
                    onOpenVehicleCare = onOpenVehicleCare
                )
            }
        }

        // Main adaptive content
        val mediaColumn: @Composable () -> Unit = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                PassengerNowPlayingCard(
                    media = media,
                    onPlayPause = onMediaPlayPause,
                    onPrevious = onMediaPrevious,
                    onNext = onMediaNext,
                    onVolumeDown = onVolumeDown,
                    onVolumeUp = onVolumeUp,
                    onToggleMute = onToggleMute,
                    onOpenMusicSources = { onOpenShortcut(PassengerShortcutId.MUSIC_SOURCES) }
                )

                // Safety reminder banner
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (drivingSafety.isVehicleMoving) {
                        palette.warningAmber.copy(alpha = 0.14f)
                    } else {
                        palette.panelElevated.copy(alpha = 0.65f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (drivingSafety.isVehicleMoving) {
                            palette.warningAmber.copy(alpha = 0.5f)
                        } else {
                            palette.borderSubtle
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("passenger_safety_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.shield(filled = true),
                            contentDescription = null,
                            tint = if (drivingSafety.isVehicleMoving) palette.warningAmber else palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (drivingSafety.isVehicleMoving) {
                                stringResource(
                                    R.string.passenger_mode_video_blocked_moving,
                                    drivingSafety.speedKmh
                                )
                            } else {
                                stringResource(R.string.passenger_mode_safety_note)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (drivingSafety.isVehicleMoving) palette.textPrimary else palette.textSecondary
                        )
                    }
                }
            }
        }

        val blockedMsgTemplate = stringResource(R.string.passenger_mode_video_blocked_moving)
        val cautionMsg = stringResource(R.string.passenger_mode_video_parked_caution)

        val shortcutsColumn: @Composable (columns: Int) -> Unit = { cols ->
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.passenger_mode_shortcuts_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )

                if (enabledShortcuts.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.panelMid,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.passenger_mode_empty_shortcuts),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    enabledShortcuts.chunked(cols).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { shortcut ->
                                val isVideoLocked = shortcut.isVideoContent &&
                                    videoAccess == PassengerVideoAccessStatus.BLOCKED_MOVING
                                val (sub, badge) = if (shortcut.isVideoContent) {
                                    videoAccessSubtitleAndBadge(videoAccess, drivingSafety.speedKmh)
                                } else {
                                    shortcut.subtitle to null
                                }
                                PassengerShortcutTile(
                                    title = shortcut.title,
                                    subtitle = sub,
                                    icon = passengerShortcutIcon(shortcut),
                                    badgeLabel = badge,
                                    isLocked = isVideoLocked,
                                    onClick = {
                                        if (isVideoLocked) {
                                            onShowMessage(
                                                String.format(
                                                    Locale.getDefault(),
                                                    blockedMsgTemplate,
                                                    drivingSafety.speedKmh
                                                )
                                            )
                                        } else {
                                            if (shortcut.isVideoContent &&
                                                videoAccess == PassengerVideoAccessStatus.PARKED_ONLY_CAUTION
                                            ) {
                                                onShowMessage(cautionMsg)
                                            }
                                            onOpenShortcut(shortcut)
                                        }
                                    },
                                    testTag = "passenger_shortcut_${shortcut.key}",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(cols - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                if (selectedApps.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.passenger_mode_apps_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    selectedApps.chunked(cols).forEach { appRow ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            appRow.forEach { app ->
                                val isVideoApp = PassengerSafetyPolicy.isLikelyVideoApp(app.label, app.packageName)
                                val isLocked = isVideoApp && videoAccess == PassengerVideoAccessStatus.BLOCKED_MOVING
                                val sub = when {
                                    isLocked -> "Blocked while vehicle is moving"
                                    isVideoApp -> "Parked only"
                                    else -> "Passenger shortcut"
                                }
                                val badge = when {
                                    isLocked -> "Locked"
                                    isVideoApp -> "Parked Only"
                                    else -> null
                                }
                                PassengerShortcutTile(
                                    title = app.label,
                                    subtitle = sub,
                                    icon = AutoDeckKiaNavGlyphs.gridApps(),
                                    badgeLabel = badge,
                                    isLocked = isLocked,
                                    onClick = {
                                        if (isLocked) {
                                            onShowMessage(
                                                String.format(
                                                    Locale.getDefault(),
                                                    blockedMsgTemplate,
                                                    drivingSafety.speedKmh
                                                )
                                            )
                                        } else {
                                            onLaunchInstalledApp(app)
                                        }
                                    },
                                    testTag = "passenger_app_${app.packageName}",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(cols - appRow.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val availableWidth = maxWidth
            if (availableWidth >= 780.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(0.42f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                    ) {
                        mediaColumn()
                    }
                    Box(
                        modifier = Modifier
                            .weight(0.58f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                    ) {
                        shortcutsColumn(2)
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    mediaColumn()
                    shortcutsColumn(if (availableWidth >= 460.dp) 2 else 1)
                }
            }
        }
    }

    if (showCustomizeDialog) {
        PassengerCustomizeDialog(
            initialConfig = config,
            installedApps = installedApps,
            onDismiss = { showCustomizeDialog = false },
            onSave = onSaveConfig
        )
    }
}
