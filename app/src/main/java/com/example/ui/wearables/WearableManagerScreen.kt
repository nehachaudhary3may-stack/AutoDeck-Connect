package com.example.ui.wearables

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.connectivity.ConnectivityCoordinator
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground
import com.example.wearables.WearableManagerController
import com.example.wearables.WearableManagerUiState
import com.example.wearables.WearableRepository

@Composable
fun WearableManagerRoute(
    connectivity: ConnectivityCoordinator?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val repository = remember(context) { WearableRepository(context.applicationContext) }
    val controller = remember(repository, connectivity) {
        WearableManagerController(repository = repository, connectivity = connectivity)
    }
    val uiState by controller.uiState.collectAsStateWithLifecycle()

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        controller.refresh()
    }

    DisposableEffect(controller, lifecycleOwner) {
        controller.start()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                controller.refresh()
            } else if (event == Lifecycle.Event.ON_PAUSE) {
                repository.stopDiscoveryScan()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            controller.destroy()
        }
    }

    WearableManagerScreen(
        uiState = uiState,
        onBack = onBack,
        onRefresh = controller::refresh,
        onRequestPermissions = {
            permissionsLauncher.launch(repository.requiredPermissions().toTypedArray())
        },
        onToggleScan = controller::toggleDiscoveryScan,
        onSelectDevice = controller::selectDevice,
        onConnectWearable = controller::connectWearable,
        onDisconnectWearable = controller::disconnectWearable,
        onToggleNotificationIntegration = controller::setNotificationIntegrationEnabled,
        onOpenBluetoothSettings = {
            runCatching { context.startActivity(repository.buildBluetoothSettingsIntent()) }
                .onFailure {
                    Toast.makeText(context, "Unable to open Bluetooth Settings.", Toast.LENGTH_SHORT).show()
                }
        },
        onOpenNotificationSettings = {
            runCatching { context.startActivity(repository.buildNotificationAccessSettingsIntent()) }
                .onFailure {
                    Toast.makeText(context, "Unable to open Notification Access Settings.", Toast.LENGTH_SHORT).show()
                }
        },
        onLaunchCompanion = { pkg ->
            val intent = repository.buildLaunchCompanionIntent(pkg)
            if (intent != null) {
                runCatching { context.startActivity(intent) }
                    .onFailure {
                        Toast.makeText(context, "Could not launch companion app.", Toast.LENGTH_SHORT).show()
                    }
            } else {
                Toast.makeText(context, "Companion app is not installed.", Toast.LENGTH_SHORT).show()
            }
        },
        onDismissMessage = controller::dismissMessage,
        modifier = modifier
    )
}

@Composable
fun WearableManagerScreen(
    uiState: WearableManagerUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onRequestPermissions: () -> Unit,
    onToggleScan: () -> Unit,
    onSelectDevice: (String) -> Unit,
    onConnectWearable: (String) -> Unit,
    onDisconnectWearable: (String) -> Unit,
    onToggleNotificationIntegration: (Boolean) -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onLaunchCompanion: (String) -> Unit,
    onDismissMessage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val topInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout)

    BackHandler(onBack = onBack)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .testTag("wearable_manager_screen")
    ) {
        ThemeDecorativeBackground(palette = palette, modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(topInsets)
                .navigationBarsPadding()
        ) {
            // Compact single-line header bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(
                    onClick = { playUiClick(); onBack() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("wearable_back_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                        contentDescription = stringResource(R.string.wearable_back_cd),
                        tint = palette.textPrimary
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.wearable_manager_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.wearable_manager_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.panelMid,
                    border = BorderStroke(1.dp, palette.borderSubtle)
                ) {
                    Text(
                        text = stringResource(R.string.wearable_optional_badge),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.accent,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                IconButton(
                    onClick = { playUiClick(); onRefresh() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("wearable_refresh_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.refresh(),
                        contentDescription = stringResource(R.string.wearable_refresh_cd),
                        tint = palette.textPrimary
                    )
                }
            }

            // Optional transient status banner
            uiState.statusMessage?.let { message ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (uiState.isErrorNotice) {
                        palette.errorCoral.copy(alpha = 0.14f)
                    } else {
                        palette.accentContainer.copy(alpha = 0.3f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (uiState.isErrorNotice) palette.errorCoral.copy(alpha = 0.45f)
                        else palette.accent.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .testTag("wearable_status_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { playUiClick(); onDismissMessage() },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("wearable_dismiss_status_button")
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.close(),
                                contentDescription = stringResource(R.string.wearable_dismiss_cd),
                                tint = palette.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val isWide = maxWidth >= 780.dp
                if (isWide) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1.05f)
                                .verticalScroll(rememberScrollState())
                                .padding(bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            WearableLeftPane(
                                uiState = uiState,
                                onRequestPermissions = onRequestPermissions,
                                onToggleScan = onToggleScan,
                                onOpenBluetoothSettings = onOpenBluetoothSettings,
                                onSelectDevice = onSelectDevice,
                                onConnectWearable = onConnectWearable,
                                onDisconnectWearable = onDisconnectWearable
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(0.95f)
                                .verticalScroll(rememberScrollState())
                                .padding(bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            WearableRightPane(
                                uiState = uiState,
                                onConnectWearable = onConnectWearable,
                                onDisconnectWearable = onDisconnectWearable,
                                onOpenBluetoothSettings = onOpenBluetoothSettings,
                                onLaunchCompanion = onLaunchCompanion,
                                onToggleNotificationIntegration = onToggleNotificationIntegration,
                                onOpenNotificationSettings = onOpenNotificationSettings
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        WearableLeftPane(
                            uiState = uiState,
                            onRequestPermissions = onRequestPermissions,
                            onToggleScan = onToggleScan,
                            onOpenBluetoothSettings = onOpenBluetoothSettings,
                            onSelectDevice = onSelectDevice,
                            onConnectWearable = onConnectWearable,
                            onDisconnectWearable = onDisconnectWearable
                        )
                        WearableRightPane(
                            uiState = uiState,
                            onConnectWearable = onConnectWearable,
                            onDisconnectWearable = onDisconnectWearable,
                            onOpenBluetoothSettings = onOpenBluetoothSettings,
                            onLaunchCompanion = onLaunchCompanion,
                            onToggleNotificationIntegration = onToggleNotificationIntegration,
                            onOpenNotificationSettings = onOpenNotificationSettings
                        )
                        Spacer(Modifier.width(1.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun WearableLeftPane(
    uiState: WearableManagerUiState,
    onRequestPermissions: () -> Unit,
    onToggleScan: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onSelectDevice: (String) -> Unit,
    onConnectWearable: (String) -> Unit,
    onDisconnectWearable: (String) -> Unit
) {
    val palette = LocalAutoDeckTheme.current

    WearableCompatibilityBanner()

    WearableEnvironmentCard(
        environment = uiState.environment,
        detectedCount = uiState.allWearables.size,
        connectedCount = uiState.connectedWearablesCount,
        nonWearablePairedCount = uiState.nonWearablePairedCount,
        onRequestPermissions = onRequestPermissions,
        onToggleScan = onToggleScan,
        onOpenBluetoothSettings = onOpenBluetoothSettings
    )

    if (uiState.allWearables.isEmpty()) {
        WearableUnavailableStateCard(
            environment = uiState.environment,
            onRequestPermissions = onRequestPermissions,
            onOpenBluetoothSettings = onOpenBluetoothSettings,
            onStartScan = onToggleScan
        )
    } else {
        if (uiState.pairedWearables.isNotEmpty()) {
            Text(
                text = "Paired Wearables (${uiState.pairedWearables.size})",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )
            uiState.pairedWearables.forEach { device ->
                WearableDeviceRowCard(
                    device = device,
                    isSelected = uiState.selectedDevice?.address == device.address,
                    onSelect = { onSelectDevice(device.address) },
                    onConnect = { onConnectWearable(device.address) },
                    onDisconnect = { onDisconnectWearable(device.address) }
                )
            }
        }

        if (uiState.discoveredWearables.isNotEmpty()) {
            Text(
                text = "Nearby Discovered (${uiState.discoveredWearables.size})",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )
            uiState.discoveredWearables.forEach { device ->
                WearableDeviceRowCard(
                    device = device,
                    isSelected = uiState.selectedDevice?.address == device.address,
                    onSelect = { onSelectDevice(device.address) },
                    onConnect = { onConnectWearable(device.address) },
                    onDisconnect = { onDisconnectWearable(device.address) }
                )
            }
        }
    }
}

@Composable
private fun WearableRightPane(
    uiState: WearableManagerUiState,
    onConnectWearable: (String) -> Unit,
    onDisconnectWearable: (String) -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onLaunchCompanion: (String) -> Unit,
    onToggleNotificationIntegration: (Boolean) -> Unit,
    onOpenNotificationSettings: () -> Unit
) {
    uiState.selectedDevice?.let { selected ->
        val matchedCompanion = selected.matchedCompanionPackage?.let { pkg ->
            uiState.companionApps.firstOrNull { it.packageName == pkg }
        }
        WearableDeviceDetailCard(
            device = selected,
            matchedCompanion = matchedCompanion,
            onConnect = { onConnectWearable(selected.address) },
            onDisconnect = { onDisconnectWearable(selected.address) },
            onOpenBluetoothSettings = onOpenBluetoothSettings,
            onLaunchCompanion = onLaunchCompanion
        )
    }

    WearableNotificationAccessCard(
        hasNotificationAccess = uiState.environment.hasNotificationAccess,
        notificationIntegrationEnabled = uiState.environment.notificationIntegrationEnabled,
        onToggleIntegration = onToggleNotificationIntegration,
        onOpenNotificationSettings = onOpenNotificationSettings
    )

    WearableCompanionAppsCard(
        companionApps = uiState.companionApps,
        onLaunchCompanion = onLaunchCompanion
    )

    WearableAdvancedNoteCard()
}
