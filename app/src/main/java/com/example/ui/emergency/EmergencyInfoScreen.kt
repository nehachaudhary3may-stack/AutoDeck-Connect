package com.example.ui.emergency

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.connectivity.BluetoothConnectivityState
import com.example.connectivity.ConnectivityActionResult
import com.example.data.VehicleProfile
import com.example.emergency.EmergencyCallCapability
import com.example.emergency.EmergencyCallHelper
import com.example.emergency.EmergencyCallOutcome
import com.example.emergency.EmergencyConfig
import com.example.emergency.EmergencyContact
import com.example.emergency.EmergencyLocationHelper
import com.example.emergency.EmergencyLocationSnapshot
import com.example.emergency.EmergencyLocationStatus
import com.example.emergency.EmergencyRepository
import com.example.emergency.EmergencyShareOutcome
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.media.LiquidGlassBackdrop
import com.example.ui.media.LiquidGlassCircleButton
import com.example.ui.media.LiquidGlassPanel
import com.example.ui.media.LiquidGlassPillButton
import com.example.ui.media.LiquidGlassTokens
import com.example.ui.media.rememberLiquidGlassTokens
import com.example.ui.theme.LocalAutoDeckTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Stateful route wiring offline-first [EmergencyRepository], real Android 10+ (API 29+) telephony,
 * SIM, network, SMS, GPS location capability inspection, runtime permission requests, and
 * [ConnectivityCoordinator.placeCall] strictly after explicit user confirmation.
 */
@Composable
fun EmergencyInfoRoute(
    vehicleProfile: VehicleProfile,
    bluetoothState: BluetoothConnectivityState,
    placeCallFn: (number: String, displayName: String?) -> ConnectivityActionResult,
    onOpenConnectivity: () -> Unit,
    onBack: () -> Unit,
    onReturnToDashboard: () -> Unit = onBack,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember(context.filesDir) {
        EmergencyRepository(File(context.filesDir, "emergency_info.json"))
    }
    val config by repository.config.collectAsStateWithLifecycle()
    var permissionRefreshTick by remember { mutableIntStateOf(0) }
    var locationSnapshot by remember { mutableStateOf(EmergencyLocationHelper.inspectCurrentSnapshot(context)) }
    var activeLocationCancel by remember { mutableStateOf<(() -> Unit)?>(null) }

    val capability = remember(context, bluetoothState, permissionRefreshTick) {
        EmergencyCallHelper.inspectCapability(context, bluetoothState)
    }

    val callPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        permissionRefreshTick++
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        permissionRefreshTick++
        locationSnapshot = EmergencyLocationHelper.inspectCurrentSnapshot(context)
    }

    fun requestFreshLocation() {
        activeLocationCancel?.invoke()
        val isOnline = EmergencyCallHelper.hasNetworkConnectivity(context)
        if (!EmergencyCallHelper.hasLocationPermission(context)) {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
            return
        }
        locationSnapshot = locationSnapshot.copy(
            status = EmergencyLocationStatus.SEARCHING,
            isOnline = isOnline,
            statusDetail = "Requesting fresh GPS fix..."
        )
        activeLocationCancel = EmergencyLocationHelper.requestSingleFix(context) { result ->
            locationSnapshot = result
            activeLocationCancel = null
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activeLocationCancel?.invoke()
            activeLocationCancel = null
        }
    }

    LaunchedEffect(repository) {
        repository.load()
    }

    EmergencyInfoScreen(
        config = config,
        vehicleProfile = vehicleProfile,
        capability = capability,
        locationSnapshot = locationSnapshot,
        onSaveConfig = { updated -> scope.launch { repository.saveConfig(updated) } },
        onSetDemoMode = { enabled -> scope.launch { repository.setDemoMode(enabled) } },
        onSaveContact = { contact -> scope.launch { repository.saveContact(contact) } },
        onDeleteContact = { id -> scope.launch { repository.deleteContact(id) } },
        onRequestPhonePermission = {
            callPermissionLauncher.launch(Manifest.permission.CALL_PHONE)
        },
        onRequestLocationPermission = {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        },
        onRefreshLocation = ::requestFreshLocation,
        onShareLocation = { recipient, message, demoMode ->
            EmergencyLocationHelper.dispatchLocationShare(
                context = context,
                recipient = recipient,
                message = message,
                demoMode = demoMode
            )
        },
        onOpenConnectivity = onOpenConnectivity,
        placeCallFn = placeCallFn,
        onBack = onBack,
        onReturnToDashboard = onReturnToDashboard,
        modifier = modifier
    )
}

/**
 * Dedicated AutoDeck Emergency SOS & Information Centre styled with AutoDeck's Liquid Glass
 * design language and refined red emergency accents.
 */
@Composable
fun EmergencyInfoScreen(
    config: EmergencyConfig,
    vehicleProfile: VehicleProfile,
    capability: EmergencyCallCapability,
    locationSnapshot: EmergencyLocationSnapshot = EmergencyLocationSnapshot(
        status = if (capability.hasLocationPermission) EmergencyLocationStatus.UNAVAILABLE else EmergencyLocationStatus.PERMISSION_REQUIRED,
        isOnline = capability.hasNetworkConnectivity,
        statusDetail = if (capability.hasLocationPermission) {
            "No recent GPS fix available yet."
        } else {
            "Location permission is not granted."
        }
    ),
    onSaveConfig: (EmergencyConfig) -> Unit,
    onSetDemoMode: (Boolean) -> Unit,
    onSaveContact: (EmergencyContact) -> Unit,
    onDeleteContact: (String) -> Unit,
    onRequestPhonePermission: () -> Unit,
    onRequestLocationPermission: () -> Unit = {},
    onRefreshLocation: () -> Unit = {},
    onShareLocation: (recipient: EmergencyContact?, message: String, demoMode: Boolean) -> EmergencyShareOutcome = { recipient, message, demoMode ->
        if (demoMode) {
            EmergencyShareOutcome.DemoPreviewed(
                recipientLabel = recipient?.let { "${it.name} (${it.phoneNumber})" } ?: "Android Share Sheet",
                previewText = message
            )
        } else {
            EmergencyShareOutcome.Unavailable("Location sharing handler unavailable in this preview.")
        }
    },
    onOpenConnectivity: () -> Unit,
    placeCallFn: (number: String, displayName: String?) -> ConnectivityActionResult,
    onBack: () -> Unit,
    onReturnToDashboard: () -> Unit = onBack,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val baseGlassTokens = rememberLiquidGlassTokens(
        palette = palette,
        albumArt = null,
        enabled = true
    )
    val emergencyRed = if (palette.isLightTheme) Color(0xFFD32F2F) else Color(0xFFFF5A5F)
    val tokens = remember(baseGlassTokens, emergencyRed) {
        baseGlassTokens.copy(
            glowSecondary = emergencyRed.copy(alpha = if (baseGlassTokens.isLight) 0.22f else 0.30f)
        )
    }

    var showEditInfoDialog by remember { mutableStateOf(false) }
    var showContactDialog by remember { mutableStateOf(false) }
    var editingContact by remember { mutableStateOf<EmergencyContact?>(null) }
    var pendingDeleteContact by remember { mutableStateOf<EmergencyContact?>(null) }
    var pendingNormalCall by remember { mutableStateOf<Pair<String, String>?>(null) }
    var selectedShareContactId by remember { mutableStateOf<String?>(null) }
    var pendingLocationShare by remember { mutableStateOf<Pair<EmergencyContact?, String>?>(null) }

    var sosCountdownActive by remember { mutableStateOf(false) }
    var sosRemainingSeconds by remember { mutableIntStateOf(config.countdownSeconds) }
    var lastOutcome by remember { mutableStateOf<EmergencyCallOutcome?>(null) }
    var lastShareOutcome by remember { mutableStateOf<EmergencyShareOutcome?>(null) }

    val demoCompletedTemplate = stringResource(R.string.emergency_demo_completed_msg)
    val shareDemoTemplate = stringResource(R.string.emergency_location_demo_done)

    fun executeConfirmedSos() {
        sosCountdownActive = false
        lastOutcome = EmergencyCallHelper.dispatchConfirmedCall(
            rawNumber = config.primaryEmergencyNumber,
            displayLabel = config.primaryEmergencyLabel,
            demoMode = config.demoModeEnabled,
            isEmergencySos = true,
            capability = capability,
            placeCallFn = placeCallFn
        )
    }

    LaunchedEffect(sosCountdownActive, config.countdownSeconds) {
        if (!sosCountdownActive) return@LaunchedEffect
        sosRemainingSeconds = config.countdownSeconds
        while (sosRemainingSeconds > 0 && sosCountdownActive) {
            delay(1000L)
            if (sosCountdownActive) {
                sosRemainingSeconds--
            }
        }
        if (sosCountdownActive && sosRemainingSeconds <= 0) {
            executeConfirmedSos()
        }
    }

    BackHandler {
        if (sosCountdownActive) {
            sosCountdownActive = false
        } else {
            onBack()
        }
    }

    LiquidGlassBackdrop(
        tokens = tokens,
        blurredArtworkSource = null,
        isPlaying = false,
        enabled = true,
        modifier = modifier
            .fillMaxSize()
            .testTag("emergency_info_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Liquid Glass Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiquidGlassCircleButton(
                    tokens = tokens,
                    diameter = 48.dp,
                    onClick = {
                        playUiClick()
                        if (sosCountdownActive) sosCountdownActive = false else onBack()
                    },
                    modifier = Modifier.testTag("emergency_back_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                        contentDescription = stringResource(R.string.cd_back),
                        tint = tokens.iconPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.emergency_title),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = tokens.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (config.demoModeEnabled) {
                            Surface(
                                color = palette.warningAmber.copy(alpha = 0.20f),
                                border = BorderStroke(1.dp, palette.warningAmber),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.testTag("emergency_demo_badge")
                            ) {
                                Text(
                                    text = stringResource(R.string.emergency_demo_badge),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = palette.warningAmber,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "${config.region.displayName} • ${stringResource(R.string.emergency_subtitle)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                LiquidGlassPillButton(
                    tokens = tokens,
                    onClick = { playUiClick(); showEditInfoDialog = true },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("emergency_edit_info_button")
                ) {
                    Icon(AutoDeckKiaNavGlyphs.edit(), contentDescription = null, tint = tokens.iconPrimary, modifier = Modifier.size(16.dp))
                    Text(
                        text = stringResource(R.string.emergency_edit_info),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = tokens.textPrimary,
                        maxLines = 1
                    )
                }

                LiquidGlassPillButton(
                    tokens = tokens,
                    onClick = {
                        playUiClick()
                        sosCountdownActive = false
                        onReturnToDashboard()
                    },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("emergency_return_dashboard_button")
                ) {
                    Icon(AutoDeckKiaNavGlyphs.home(), contentDescription = null, tint = tokens.iconPrimary, modifier = Modifier.size(16.dp))
                    Text(
                        text = stringResource(R.string.emergency_return_dashboard),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = tokens.textPrimary,
                        maxLines = 1
                    )
                }
            }

            // Keep live call & share status feedback pinned above the scroll area so it is always visible.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnimatedVisibility(visible = lastOutcome != null, enter = fadeIn(), exit = fadeOut()) {
                    lastOutcome?.let { outcome ->
                        EmergencyStatusBanner(
                            outcome = outcome,
                            demoCompletedTemplate = demoCompletedTemplate,
                            onDismiss = { lastOutcome = null }
                        )
                    }
                }

                AnimatedVisibility(visible = lastShareOutcome != null, enter = fadeIn(), exit = fadeOut()) {
                    lastShareOutcome?.let { shareOutcome ->
                        EmergencyShareStatusBanner(
                            outcome = shareOutcome,
                            demoTemplate = shareDemoTemplate,
                            onDismiss = { lastShareOutcome = null }
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val triggerSosAction = {
                        playUiClick()
                        sosRemainingSeconds = config.countdownSeconds
                        sosCountdownActive = true
                    }
                    val shareAction = { recipient: EmergencyContact? ->
                        playUiClick()
                        val msg = EmergencyLocationHelper.formatShareMessage(
                            snapshot = locationSnapshot,
                            vehicleProfile = vehicleProfile,
                            config = config
                        )
                        pendingLocationShare = recipient to msg
                    }

                    if (maxWidth >= 780.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            EmergencyLeftSosColumn(
                                tokens = tokens,
                                emergencyRed = emergencyRed,
                                config = config,
                                capability = capability,
                                locationSnapshot = locationSnapshot,
                                selectedShareContactId = selectedShareContactId,
                                onSelectShareContactId = { selectedShareContactId = it },
                                onRequestLocationPermission = { playUiClick(); onRequestLocationPermission() },
                                onRefreshLocation = { playUiClick(); onRefreshLocation() },
                                onPreviewShareLocation = shareAction,
                                onTriggerSos = triggerSosAction,
                                onSetDemoMode = { playUiClick(); onSetDemoMode(it) },
                                onRequestPhonePermission = { playUiClick(); onRequestPhonePermission() },
                                onOpenConnectivity = { playUiClick(); onOpenConnectivity() },
                                modifier = Modifier.weight(0.98f)
                            )
                            EmergencyRightInfoColumn(
                                tokens = tokens,
                                emergencyRed = emergencyRed,
                                config = config,
                                vehicleProfile = vehicleProfile,
                                onEditInfo = { playUiClick(); showEditInfoDialog = true },
                                onAddContact = {
                                    playUiClick()
                                    editingContact = null
                                    showContactDialog = true
                                },
                                onEditContact = { contact ->
                                    playUiClick()
                                    editingContact = contact
                                    showContactDialog = true
                                },
                                onDeleteContact = { contact ->
                                    playUiClick()
                                    pendingDeleteContact = contact
                                },
                                onCallContact = { name, number ->
                                    playUiClick()
                                    pendingNormalCall = name to number
                                },
                                modifier = Modifier.weight(1.22f)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            EmergencyLeftSosColumn(
                                tokens = tokens,
                                emergencyRed = emergencyRed,
                                config = config,
                                capability = capability,
                                locationSnapshot = locationSnapshot,
                                selectedShareContactId = selectedShareContactId,
                                onSelectShareContactId = { selectedShareContactId = it },
                                onRequestLocationPermission = { playUiClick(); onRequestLocationPermission() },
                                onRefreshLocation = { playUiClick(); onRefreshLocation() },
                                onPreviewShareLocation = shareAction,
                                onTriggerSos = triggerSosAction,
                                onSetDemoMode = { playUiClick(); onSetDemoMode(it) },
                                onRequestPhonePermission = { playUiClick(); onRequestPhonePermission() },
                                onOpenConnectivity = { playUiClick(); onOpenConnectivity() },
                                modifier = Modifier.fillMaxWidth()
                            )
                            EmergencyRightInfoColumn(
                                tokens = tokens,
                                emergencyRed = emergencyRed,
                                config = config,
                                vehicleProfile = vehicleProfile,
                                onEditInfo = { playUiClick(); showEditInfoDialog = true },
                                onAddContact = {
                                    playUiClick()
                                    editingContact = null
                                    showContactDialog = true
                                },
                                onEditContact = { contact ->
                                    playUiClick()
                                    editingContact = contact
                                    showContactDialog = true
                                },
                                onDeleteContact = { contact ->
                                    playUiClick()
                                    pendingDeleteContact = contact
                                },
                                onCallContact = { name, number ->
                                    playUiClick()
                                    pendingNormalCall = name to number
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }

    if (sosCountdownActive) {
        SosCountdownDialog(
            primaryNumber = config.primaryEmergencyNumber,
            primaryLabel = config.primaryEmergencyLabel,
            remainingSeconds = sosRemainingSeconds,
            totalSeconds = config.countdownSeconds,
            demoMode = config.demoModeEnabled,
            onConfirmNow = { playUiClick(); executeConfirmedSos() },
            onCancel = { playUiClick(); sosCountdownActive = false }
        )
    }

    if (showEditInfoDialog) {
        EmergencyInfoEditorDialog(
            initial = config,
            onSave = { updated ->
                onSaveConfig(updated)
                showEditInfoDialog = false
            },
            onDismiss = { showEditInfoDialog = false }
        )
    }

    if (showContactDialog) {
        EmergencyContactEditorDialog(
            initial = editingContact,
            onSave = { contact ->
                onSaveContact(contact)
                showContactDialog = false
                editingContact = null
            },
            onDismiss = {
                showContactDialog = false
                editingContact = null
            }
        )
    }

    pendingNormalCall?.let { (name, number) ->
        ContactCallConfirmDialog(
            contactName = name,
            phoneNumber = number,
            primaryEmergencyNumber = config.primaryEmergencyNumber,
            demoMode = config.demoModeEnabled,
            onConfirmCall = {
                playUiClick()
                pendingNormalCall = null
                lastOutcome = EmergencyCallHelper.dispatchConfirmedCall(
                    rawNumber = number,
                    displayLabel = name,
                    demoMode = config.demoModeEnabled,
                    isEmergencySos = false,
                    capability = capability,
                    placeCallFn = placeCallFn
                )
            },
            onDismiss = { pendingNormalCall = null }
        )
    }

    pendingLocationShare?.let { (recipient, message) ->
        LocationShareConfirmDialog(
            recipientLabel = recipient?.let { "${it.name} (${it.phoneNumber})" }
                ?: stringResource(R.string.emergency_location_share_sheet),
            previewMessage = message,
            hasFreshCoordinates = locationSnapshot.hasFreshCoordinates,
            demoMode = config.demoModeEnabled,
            onConfirmShare = {
                playUiClick()
                pendingLocationShare = null
                lastShareOutcome = onShareLocation(recipient, message, config.demoModeEnabled)
            },
            onDismiss = { pendingLocationShare = null }
        )
    }

    pendingDeleteContact?.let { target ->
        DeleteEmergencyContactDialog(
            contact = target,
            onConfirm = {
                playUiClick()
                onDeleteContact(target.id)
                if (selectedShareContactId == target.id) selectedShareContactId = null
                pendingDeleteContact = null
            },
            onDismiss = { pendingDeleteContact = null }
        )
    }
}

@Composable
private fun EmergencyStatusBanner(
    outcome: EmergencyCallOutcome,
    demoCompletedTemplate: String,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val (color, message, icon) = when (outcome) {
        is EmergencyCallOutcome.DemoSimulated -> Triple(
            palette.warningAmber,
            String.format(demoCompletedTemplate, outcome.number, outcome.label),
            AutoDeckKiaNavGlyphs.checkCircle()
        )
        is EmergencyCallOutcome.CallInitiated -> Triple(
            palette.statusGreen,
            outcome.message,
            AutoDeckKiaNavGlyphs.checkCircle()
        )
        is EmergencyCallOutcome.DialerHandoff -> Triple(
            palette.accent,
            outcome.message,
            AutoDeckKiaNavGlyphs.info()
        )
        is EmergencyCallOutcome.PermissionRequired -> Triple(
            palette.warningAmber,
            outcome.rationale,
            AutoDeckKiaNavGlyphs.warning()
        )
        is EmergencyCallOutcome.Unavailable -> Triple(
            palette.errorCoral,
            outcome.message,
            AutoDeckKiaNavGlyphs.warning()
        )
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("emergency_status_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = palette.textPrimary,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.close(),
                    contentDescription = "Dismiss status",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun EmergencyShareStatusBanner(
    outcome: EmergencyShareOutcome,
    demoTemplate: String,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val (color, message, icon) = when (outcome) {
        is EmergencyShareOutcome.DemoPreviewed -> Triple(
            palette.warningAmber,
            String.format(demoTemplate, outcome.recipientLabel),
            AutoDeckKiaNavGlyphs.checkCircle()
        )
        is EmergencyShareOutcome.HandoffOpened -> Triple(
            palette.accent,
            outcome.message,
            AutoDeckKiaNavGlyphs.info()
        )
        is EmergencyShareOutcome.Unavailable -> Triple(
            palette.errorCoral,
            outcome.message,
            AutoDeckKiaNavGlyphs.warning()
        )
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("emergency_share_status_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = palette.textPrimary,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.close(),
                    contentDescription = "Dismiss share status",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun EmergencyLeftSosColumn(
    tokens: LiquidGlassTokens,
    emergencyRed: Color,
    config: EmergencyConfig,
    capability: EmergencyCallCapability,
    locationSnapshot: EmergencyLocationSnapshot,
    selectedShareContactId: String?,
    onSelectShareContactId: (String?) -> Unit,
    onRequestLocationPermission: () -> Unit,
    onRefreshLocation: () -> Unit,
    onPreviewShareLocation: (EmergencyContact?) -> Unit,
    onTriggerSos: () -> Unit,
    onSetDemoMode: (Boolean) -> Unit,
    onRequestPhonePermission: () -> Unit,
    onOpenConnectivity: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Dedicated Emergency SOS Glass Card with refined red accent tint
        LiquidGlassPanel(
            tokens = tokens,
            shape = RoundedCornerShape(22.dp),
            elevation = 14.dp,
            borderWidth = 1.15.dp,
            fillBrushOverride = Brush.verticalGradient(
                listOf(
                    (if (config.demoModeEnabled) palette.warningAmber else emergencyRed)
                        .copy(alpha = if (tokens.isLight) 0.14f else 0.18f),
                    tokens.glassTintBottom
                )
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.emergency_sos_zone_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (config.demoModeEnabled) palette.warningAmber else emergencyRed
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = (if (config.demoModeEnabled) palette.warningAmber else emergencyRed).copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = if (config.demoModeEnabled) "SIMULATION" else "EMERGENCY CALL",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (config.demoModeEnabled) palette.warningAmber else emergencyRed,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }

                SosHeroButton(
                    primaryNumber = config.primaryEmergencyNumber,
                    primaryLabel = config.primaryEmergencyLabel,
                    demoMode = config.demoModeEnabled,
                    countdownSeconds = config.countdownSeconds,
                    onTriggerSos = onTriggerSos
                )

                Text(
                    text = stringResource(R.string.emergency_sos_zone_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textSecondary
                )
            }
        }

        // Location Sharing Glass Card (balanced in left column right below SOS)
        EmergencyLocationShareCard(
            tokens = tokens,
            emergencyRed = emergencyRed,
            config = config,
            capability = capability,
            locationSnapshot = locationSnapshot,
            selectedShareContactId = selectedShareContactId,
            onSelectShareContactId = onSelectShareContactId,
            onRequestLocationPermission = onRequestLocationPermission,
            onRefreshLocation = onRefreshLocation,
            onPreviewShareLocation = onPreviewShareLocation
        )

        // Demo / Test Mode Glass Card
        LiquidGlassPanel(
            tokens = tokens,
            shape = RoundedCornerShape(18.dp),
            elevation = 8.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.emergency_demo_mode_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = tokens.textPrimary
                    )
                    Text(
                        text = stringResource(R.string.emergency_demo_mode_desc),
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.textSecondary
                    )
                }
                Switch(
                    checked = config.demoModeEnabled,
                    onCheckedChange = onSetDemoMode,
                    colors = SwitchDefaults.colors(checkedTrackColor = palette.warningAmber),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("emergency_demo_mode_switch")
                )
            }
        }

        // Calling Capability, SIM & Network Status Card
        LiquidGlassPanel(
            tokens = tokens,
            shape = RoundedCornerShape(18.dp),
            elevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("emergency_capability_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Text(
                    text = stringResource(R.string.emergency_capability_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = tokens.textPrimary
                )
                CapabilityStatusLine(
                    label = "Bluetooth Hands-Free",
                    value = if (capability.hasHfpConnection) {
                        capability.connectedPhoneName.ifBlank { "Connected" }
                    } else {
                        "Not connected"
                    },
                    isReady = capability.hasHfpConnection
                )
                CapabilityStatusLine(
                    label = "SIM Card",
                    value = capability.simState.label,
                    isReady = capability.simState == com.example.emergency.EmergencySimState.READY
                )
                CapabilityStatusLine(
                    label = "Network Connectivity",
                    value = if (capability.hasNetworkConnectivity) "Online" else "Offline",
                    isReady = capability.hasNetworkConnectivity
                )
                CapabilityStatusLine(
                    label = "Phone Permission",
                    value = if (capability.hasCallPhonePermission) "Granted" else "Not granted",
                    isReady = capability.hasCallPhonePermission
                )
                CapabilityStatusLine(
                    label = "Dialer Handler",
                    value = if (capability.hasDialerHandler) "Available" else "Unavailable",
                    isReady = capability.hasDialerHandler
                )
                CapabilityStatusLine(
                    label = "SMS / Messaging App",
                    value = if (capability.hasSmsHandler) "Available" else "Share sheet only",
                    isReady = capability.hasSmsHandler
                )
                Text(
                    text = capability.summaryLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!capability.hasCallPhonePermission) {
                        OutlinedButton(
                            onClick = onRequestPhonePermission,
                            border = BorderStroke(1.dp, tokens.accent),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("emergency_grant_permission_button")
                        ) {
                            Text(
                                text = stringResource(R.string.emergency_grant_phone_perm),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onOpenConnectivity,
                        border = BorderStroke(1.dp, tokens.glassBorderEdge),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("emergency_open_connectivity_button")
                    ) {
                        Icon(AutoDeckKiaVehicleMediaGlyphs.bluetooth(), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.emergency_open_connectivity), maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun CapabilityStatusLine(
    label: String,
    value: String,
    isReady: Boolean
) {
    val palette = LocalAutoDeckTheme.current
    val dotColor = if (isReady) palette.statusGreen else palette.warningAmber
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(modifier = Modifier.size(8.dp).background(dotColor, CircleShape))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = palette.textSecondary,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = if (isReady) palette.statusGreen else palette.textPrimary
        )
    }
}

@Composable
private fun EmergencyLocationShareCard(
    tokens: LiquidGlassTokens,
    emergencyRed: Color,
    config: EmergencyConfig,
    capability: EmergencyCallCapability,
    locationSnapshot: EmergencyLocationSnapshot,
    selectedShareContactId: String?,
    onSelectShareContactId: (String?) -> Unit,
    onRequestLocationPermission: () -> Unit,
    onRefreshLocation: () -> Unit,
    onPreviewShareLocation: (EmergencyContact?) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    LiquidGlassPanel(
        tokens = tokens,
        shape = RoundedCornerShape(18.dp),
        elevation = 10.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("emergency_location_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val (badgeLabel, badgeColor) = when (locationSnapshot.status) {
                EmergencyLocationStatus.FRESH -> "Current Fix" to palette.statusGreen
                EmergencyLocationStatus.STALE -> "Outdated Fix" to palette.warningAmber
                EmergencyLocationStatus.SEARCHING -> "Searching GPS…" to tokens.accent
                EmergencyLocationStatus.PERMISSION_REQUIRED -> "Permission Needed" to palette.warningAmber
                EmergencyLocationStatus.LOCATION_DISABLED -> "GPS Off" to palette.warningAmber
                EmergencyLocationStatus.UNAVAILABLE -> "Unavailable" to emergencyRed
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        AutoDeckKiaNavGlyphs.locationPin(filled = locationSnapshot.hasFreshCoordinates),
                        contentDescription = null,
                        tint = badgeColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.emergency_location_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = tokens.textPrimary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = badgeColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = badgeColor,
                            modifier = Modifier
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                .testTag("emergency_location_status_badge")
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = (if (locationSnapshot.isOnline) palette.statusGreen else palette.warningAmber).copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = if (locationSnapshot.isOnline) "Online" else "Offline",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (locationSnapshot.isOnline) palette.statusGreen else palette.warningAmber,
                            modifier = Modifier
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                .testTag("emergency_location_connectivity_badge")
                        )
                    }
                }
            }

            if (locationSnapshot.hasFreshCoordinates) {
                val coords = String.format(
                    Locale.US,
                    "%.6f, %.6f",
                    locationSnapshot.latitude,
                    locationSnapshot.longitude
                )
                val timeLabel = if (locationSnapshot.fixTimestampMs > 0L) {
                    SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(locationSnapshot.fixTimestampMs))
                } else {
                    "Just now"
                }
                InfoRow("Coordinates", coords)
                InfoRow("Fix Time", "$timeLabel (${locationSnapshot.provider})")
            } else {
                Text(
                    text = locationSnapshot.statusDetail,
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary
                )
            }

            val selectedContact = config.contacts.firstOrNull { it.id == selectedShareContactId }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    onClick = { onSelectShareContactId(null) },
                    shape = RoundedCornerShape(50),
                    color = if (selectedContact == null) tokens.accent.copy(alpha = 0.22f) else tokens.glassTintTop,
                    border = BorderStroke(1.dp, if (selectedContact == null) tokens.accent else tokens.glassBorderEdge),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(
                        text = stringResource(R.string.emergency_location_share_sheet),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (selectedContact == null) tokens.accent else tokens.textPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                config.contacts.forEach { contact ->
                    val active = contact.id == selectedShareContactId
                    Surface(
                        onClick = { onSelectShareContactId(contact.id) },
                        shape = RoundedCornerShape(50),
                        color = if (active) tokens.accent.copy(alpha = 0.22f) else tokens.glassTintTop,
                        border = BorderStroke(1.dp, if (active) tokens.accent else tokens.glassBorderEdge),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text(
                            text = contact.name,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (active) tokens.accent else tokens.textPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (locationSnapshot.status == EmergencyLocationStatus.PERMISSION_REQUIRED || !capability.hasLocationPermission) {
                    OutlinedButton(
                        onClick = onRequestLocationPermission,
                        border = BorderStroke(1.dp, tokens.accent),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("emergency_location_grant_button")
                    ) {
                        Text(stringResource(R.string.emergency_location_grant_perm), maxLines = 1)
                    }
                } else {
                    OutlinedButton(
                        onClick = onRefreshLocation,
                        border = BorderStroke(1.dp, tokens.glassBorderEdge),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("emergency_location_refresh_button")
                    ) {
                        Icon(AutoDeckKiaNavGlyphs.refresh(), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(stringResource(R.string.emergency_location_refresh), maxLines = 1)
                    }
                }
                Button(
                    onClick = { onPreviewShareLocation(selectedContact) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = tokens.accent,
                        contentColor = tokens.onAccent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("emergency_location_share_button")
                ) {
                    Text(
                        text = stringResource(R.string.emergency_location_share_btn),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun EmergencyRightInfoColumn(
    tokens: LiquidGlassTokens,
    emergencyRed: Color,
    config: EmergencyConfig,
    vehicleProfile: VehicleProfile,
    onEditInfo: () -> Unit,
    onAddContact: () -> Unit,
    onEditContact: (EmergencyContact) -> Unit,
    onDeleteContact: (EmergencyContact) -> Unit,
    onCallContact: (name: String, number: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Vehicle & Driver Emergency Glass Card
        LiquidGlassPanel(
            tokens = tokens,
            shape = RoundedCornerShape(18.dp),
            elevation = 8.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            AutoDeckKiaVehicleMediaGlyphs.car(filled = true),
                            contentDescription = null,
                            tint = tokens.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.emergency_vehicle_info_title),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = tokens.textPrimary
                        )
                    }
                    OutlinedButton(
                        onClick = onEditInfo,
                        border = BorderStroke(1.dp, tokens.glassBorderEdge),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("Edit", maxLines = 1)
                    }
                }

                val vehicleLine = listOfNotNull(
                    vehicleProfile.displayVehicleTitle.takeIf { it.isNotBlank() },
                    vehicleProfile.registrationNumber.takeIf { it.isNotBlank() }
                ).joinToString("  •  ")
                if (vehicleLine.isNotBlank()) {
                    InfoRow("Vehicle", vehicleLine)
                }
                if (vehicleProfile.driverName.isNotBlank()) {
                    InfoRow("Driver", vehicleProfile.driverName)
                }
                if (config.bloodGroup.isNotBlank()) {
                    InfoRow("Blood Group", config.bloodGroup)
                }
                if (config.roadsideAssistanceNumber.isNotBlank()) {
                    InfoRow("Roadside Assistance", config.roadsideAssistanceNumber)
                }
                if (config.insuranceHelpline.isNotBlank()) {
                    InfoRow("Insurance Helpline", config.insuranceHelpline)
                }
                if (config.medicalNotes.isNotBlank()) {
                    InfoRow("Medical Notes", config.medicalNotes)
                }
                if (config.bloodGroup.isBlank() && config.medicalNotes.isBlank() &&
                    config.roadsideAssistanceNumber.isBlank() && config.insuranceHelpline.isBlank()
                ) {
                    Text(
                        text = stringResource(R.string.emergency_no_saved_medical),
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary
                    )
                }
            }
        }

        // Region-Aware Emergency Quick Reference (read-only suggestions)
        LiquidGlassPanel(
            tokens = tokens,
            shape = RoundedCornerShape(18.dp),
            elevation = 8.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "${config.region.displayName} Emergency Numbers",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = tokens.textPrimary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    config.region.suggestions.forEach { item ->
                        val isPrimary = item.number == config.primaryEmergencyNumber
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isPrimary) emergencyRed.copy(alpha = 0.14f) else tokens.glassTintTop,
                            border = BorderStroke(
                                1.dp,
                                if (isPrimary) emergencyRed else tokens.glassBorderEdge
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(1.dp)
                            ) {
                                Text(
                                    text = item.number,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (isPrimary) emergencyRed else tokens.textPrimary
                                )
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.textSecondary
                                )
                            }
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.emergency_india_ref_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textSecondary
                )
            }
        }

        // Additional Emergency Contacts (clearly labeled as normal Contact Shortcuts)
        LiquidGlassPanel(
            tokens = tokens,
            shape = RoundedCornerShape(18.dp),
            elevation = 8.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = stringResource(R.string.emergency_contacts_title),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = tokens.textPrimary
                        )
                        Surface(
                            color = palette.accentContainer,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = stringResource(R.string.emergency_contacts_badge),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.accent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Button(
                        onClick = onAddContact,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("emergency_add_contact_button")
                    ) {
                        Icon(AutoDeckKiaNavGlyphs.add(), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.emergency_add_contact))
                    }
                }

                if (config.contacts.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.emergency_contacts_empty_title),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = tokens.textPrimary
                        )
                        Text(
                            text = stringResource(R.string.emergency_contacts_empty_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary
                        )
                    }
                } else {
                    config.contacts.forEach { contact ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = tokens.glassTintTop,
                            border = BorderStroke(1.dp, tokens.glassBorderEdge),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .background(palette.accentContainer, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        AutoDeckKiaNavGlyphs.person(filled = true),
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = contact.name,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = tokens.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = listOfNotNull(
                                            contact.phoneNumber,
                                            contact.relationship.takeIf { it.isNotBlank() },
                                            contact.notes.takeIf { it.isNotBlank() }
                                        ).joinToString(" • "),
                                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                        color = tokens.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onCallContact(contact.name, contact.phoneNumber) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("emergency_contact_call_${contact.id}")
                                ) {
                                    Icon(
                                        imageVector = AutoDeckKiaVehicleMediaGlyphs.phone(filled = true),
                                        contentDescription = "Call ${contact.name}",
                                        tint = palette.statusGreen,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onEditContact(contact) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("emergency_contact_edit_${contact.id}")
                                ) {
                                    Icon(
                                        imageVector = AutoDeckKiaNavGlyphs.edit(),
                                        contentDescription = "Edit ${contact.name}",
                                        tint = palette.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteContact(contact) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("emergency_contact_delete_${contact.id}")
                                ) {
                                    Icon(
                                        imageVector = AutoDeckKiaNavGlyphs.delete(),
                                        contentDescription = "Remove ${contact.name}",
                                        tint = palette.errorCoral,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Android System & Safety Restrictions Card
        LiquidGlassPanel(
            tokens = tokens,
            shape = RoundedCornerShape(18.dp),
            elevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("emergency_restrictions_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        AutoDeckKiaNavGlyphs.info(),
                        contentDescription = null,
                        tint = tokens.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.emergency_restrictions_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = tokens.textPrimary
                    )
                }
                Text(
                    text = stringResource(R.string.emergency_restrictions_body),
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.textSecondary
                )
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = palette.textSecondary,
            modifier = Modifier.width(126.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = palette.textPrimary,
            modifier = Modifier.weight(1f)
        )
    }
}
