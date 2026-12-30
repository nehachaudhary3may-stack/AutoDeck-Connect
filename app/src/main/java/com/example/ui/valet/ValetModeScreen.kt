package com.example.ui.valet

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.launcher.InstalledApp
import com.example.menu.ValetAuthMode
import com.example.menu.ValetCredentialHasher
import com.example.menu.ValetLockoutConfig
import com.example.menu.ValetModeConfig
import com.example.menu.ValetVerificationResult
import com.example.menu.VehicleShortcutId
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.theme.LocalAutoDeckTheme

/**
 * Upgraded Valet Mode Configuration & Security Screen.
 *
 * Supports all 4 owner-configurable passkey modes (Disabled, 6-Digit PIN, 14-Digit PIN,
 * Owner Phone Number) via a custom numeric dial pad with zero plaintext credential storage,
 * progressive temporary lockout settings, one-time Owner Recovery Key setup, privacy
 * rule toggles, and owner-authenticated Security Attempt History.
 */
@Composable
fun ValetModeScreen(
    config: ValetModeConfig,
    installedApps: List<InstalledApp>,
    onBack: () -> Unit,
    onActivateValetMode: (authMode: ValetAuthMode, credential: String) -> String?,
    onAttemptExitValetMode: (String) -> ValetVerificationResult,
    onUpdateLockoutConfig: (ValetLockoutConfig) -> Unit,
    onRegenerateRecoveryCode: () -> String,
    onVerifyOwnerCredential: (String) -> Boolean,
    onClearSecurityHistory: (String) -> Boolean,
    onUpdatePrivacyConfig: (
        hiddenVehicleShortcutKeys: Set<String>,
        hiddenAppPackages: Set<String>,
        hideOwnerAndRegistration: Boolean,
        hideVehicleDocuments: Boolean,
        hideRecentCallsAndShortcuts: Boolean
    ) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    var selectedMode by remember(config.authMode) { mutableStateOf(config.authMode) }
    var credentialInput by remember { mutableStateOf("") }
    var confirmInput by remember { mutableStateOf("") }
    var awaitingConfirmation by remember { mutableStateOf(false) }
    var setupError by remember { mutableStateOf<String?>(null) }
    var oneTimeRecoveryCodeDialog by remember { mutableStateOf<String?>(null) }
    var exitCredentialInput by remember { mutableStateOf("") }
    var exitError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .padding(horizontal = 24.dp, vertical = 18.dp)
            .verticalScroll(rememberScrollState())
            .testTag("valet_mode_screen"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IconButton(
                onClick = {
                    playUiClick()
                    onBack()
                },
                modifier = Modifier.testTag("valet_back_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                    contentDescription = "Back",
                    tint = palette.iconPrimary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Valet Mode",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
                Text(
                    text = "Encrypted in-app privacy shield with lockout & recovery (separate from Quiet Mode)",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
            Surface(
                color = if (config.isEnabled) palette.warningAmber.copy(alpha = 0.2f) else palette.panelElevated,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, if (config.isEnabled) palette.warningAmber else palette.borderSubtle)
            ) {
                Text(
                    text = if (config.isEnabled) "ACTIVE" else "OFF",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (config.isEnabled) palette.warningAmber else palette.textSecondary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }

        // Honest scope disclaimer
        Surface(
            color = palette.panelMid,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, palette.borderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(AutoDeckKiaNavGlyphs.shield(), contentDescription = null, tint = palette.accent)
                Text(
                    text = "Valet Mode protects in-app privacy by hiding selected personal details, documents, and shortcuts inside AutoDeck. Credentials are protected with Android Keystore encryption and salted hashing. It does NOT restrict vehicle speed, engine power, ignition, or physical access.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }

        if (config.isEnabled) {
            Surface(
                color = palette.panelMid,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, palette.warningAmber.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(AutoDeckKiaNavGlyphs.lock(), contentDescription = null, tint = palette.warningAmber)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Valet Mode is Active",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                    }
                    if (!config.requiresExitVerification || config.authMode == ValetAuthMode.DISABLED) {
                        Button(
                            onClick = {
                                playUiClick()
                                onAttemptExitValetMode("")
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.onAccent
                            ),
                            modifier = Modifier
                                .height(50.dp)
                                .testTag("valet_exit_button")
                        ) {
                            Icon(AutoDeckKiaNavGlyphs.unlock(), contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Exit Valet Mode")
                        }
                    } else {
                        ValetPinDialPad(
                            value = exitCredentialInput,
                            onValueChange = {
                                exitCredentialInput = it
                                exitError = null
                            },
                            onConfirm = {
                                val res = onAttemptExitValetMode(exitCredentialInput)
                                exitCredentialInput = ""
                                exitError = when (res) {
                                    is ValetVerificationResult.Success -> null
                                    is ValetVerificationResult.Failure -> "Incorrect credential. Please try again."
                                    is ValetVerificationResult.LockedOut -> "Temporary lockout active."
                                }
                            },
                            minLength = config.authMode.minDigits.coerceAtLeast(4),
                            maxLength = config.authMode.maxDigits.coerceAtLeast(4),
                            exactLength = config.authMode.exactLength,
                            confirmLabel = "Exit Valet Mode",
                            errorMessage = exitError,
                            lockoutRemainingSeconds = config.lockoutState.remainingSeconds()
                        )
                    }
                }
            }
        } else {
            // Setup Passkey + Privacy Rules Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.Top
            ) {
                // Owner Passkey Configuration Card
                Surface(
                    color = palette.panelMid,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier.weight(0.52f)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Owner Passkey Configuration",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Choose how exiting Valet Mode and viewing Security History are protected.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )

                        // Mode selector chips
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ValetAuthMode.entries.take(2).forEach { mode ->
                                FilterChip(
                                    selected = selectedMode == mode,
                                    onClick = {
                                        playUiClick()
                                        selectedMode = mode
                                        credentialInput = ""
                                        confirmInput = ""
                                        awaitingConfirmation = false
                                        setupError = null
                                    },
                                    label = { Text(mode.shortLabel) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("valet_mode_${mode.key}")
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ValetAuthMode.entries.drop(2).forEach { mode ->
                                FilterChip(
                                    selected = selectedMode == mode,
                                    onClick = {
                                        playUiClick()
                                        selectedMode = mode
                                        credentialInput = ""
                                        confirmInput = ""
                                        awaitingConfirmation = false
                                        setupError = null
                                    },
                                    label = { Text(mode.shortLabel) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("valet_mode_${mode.key}")
                                )
                            }
                        }

                        Text(
                            text = selectedMode.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )

                        if (selectedMode == ValetAuthMode.DISABLED) {
                            Button(
                                onClick = {
                                    playUiClick()
                                    val generatedRecovery = onActivateValetMode(ValetAuthMode.DISABLED, "")
                                    if (generatedRecovery != null) {
                                        oneTimeRecoveryCodeDialog = generatedRecovery
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.accent,
                                    contentColor = palette.onAccent
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("valet_activate_button")
                            ) {
                                Icon(AutoDeckKiaNavGlyphs.lock(), contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Activate Valet Mode (No PIN)")
                            }
                        } else {
                            val currentStepValue = if (awaitingConfirmation) confirmInput else credentialInput
                            ValetPinDialPad(
                                value = currentStepValue,
                                onValueChange = { next ->
                                    setupError = null
                                    if (awaitingConfirmation) confirmInput = next else credentialInput = next
                                },
                                onConfirm = {
                                    if (!awaitingConfirmation) {
                                        if (!ValetCredentialHasher.isValidCredentialFormat(credentialInput, selectedMode)) {
                                            setupError = when (selectedMode) {
                                                ValetAuthMode.PIN_6 -> "Enter exactly 6 digits."
                                                ValetAuthMode.PIN_14 -> "Enter exactly 14 digits."
                                                ValetAuthMode.OWNER_PHONE -> "Enter 7 to 15 phone digits."
                                                ValetAuthMode.DISABLED -> null
                                            }
                                        } else {
                                            awaitingConfirmation = true
                                            confirmInput = ""
                                            setupError = null
                                        }
                                    } else {
                                        if (confirmInput != credentialInput) {
                                            setupError = "Entries do not match. Re-enter passkey."
                                            credentialInput = ""
                                            confirmInput = ""
                                            awaitingConfirmation = false
                                        } else {
                                            val newRecovery = onActivateValetMode(selectedMode, credentialInput)
                                            credentialInput = ""
                                            confirmInput = ""
                                            awaitingConfirmation = false
                                            setupError = null
                                            if (newRecovery != null) {
                                                oneTimeRecoveryCodeDialog = newRecovery
                                            }
                                        }
                                    }
                                },
                                minLength = selectedMode.minDigits,
                                maxLength = selectedMode.maxDigits,
                                exactLength = selectedMode.exactLength,
                                confirmLabel = if (awaitingConfirmation) "Confirm & Activate" else "Next: Confirm Passkey",
                                errorMessage = setupError,
                                helperMessage = if (awaitingConfirmation) {
                                    "Re-enter the same passkey to confirm activation."
                                } else {
                                    when (selectedMode) {
                                        ValetAuthMode.OWNER_PHONE -> "Enter digits only. Your number is never shown or logged."
                                        else -> "Use the keypad to set your private passkey."
                                    }
                                }
                            )
                            if (awaitingConfirmation) {
                                OutlinedButton(
                                    onClick = {
                                        playUiClick()
                                        awaitingConfirmation = false
                                        confirmInput = ""
                                        setupError = null
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                ) {
                                    Text("Change Passkey")
                                }
                            }
                        }
                    }
                }

                // Privacy Protections + Lockout + Recovery Column
                Column(
                    modifier = Modifier.weight(0.48f),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Lockout & Recovery Card
                    val lockout = config.lockoutConfig.normalized()
                    Surface(
                        color = palette.panelMid,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Temporary Lockout & Recovery",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                            PrivacyToggleRow(
                                label = "Escalating cooldown after failed attempts",
                                checked = lockout.enabled,
                                onCheckedChange = {
                                    onUpdateLockoutConfig(lockout.copy(enabled = it))
                                }
                            )
                            if (lockout.enabled) {
                                Text(
                                    text = "Lock after failed attempts:",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.textSecondary
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(3, 5, 7).forEach { count ->
                                        FilterChip(
                                            selected = lockout.maxAttemptsBeforeLockout == count,
                                            onClick = {
                                                playUiClick()
                                                onUpdateLockoutConfig(lockout.copy(maxAttemptsBeforeLockout = count))
                                            },
                                            label = { Text("$count tries") },
                                            modifier = Modifier.height(48.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "Initial cooldown (escalates up to 10 min):",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.textSecondary
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(30, 60, 120).forEach { sec ->
                                        FilterChip(
                                            selected = lockout.baseLockoutSeconds == sec,
                                            onClick = {
                                                playUiClick()
                                                onUpdateLockoutConfig(lockout.copy(baseLockoutSeconds = sec))
                                            },
                                            label = { Text(if (sec < 60) "${sec}s" else "${sec / 60}m") },
                                            modifier = Modifier.height(48.dp)
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (config.hasRecoveryConfigured) "Owner Recovery Key configured" else "Owner Recovery Key not set",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = "Bypasses temporary lockout if you forget your PIN.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        playUiClick()
                                        oneTimeRecoveryCodeDialog = onRegenerateRecoveryCode()
                                    },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("valet_generate_recovery_button")
                                ) {
                                    Icon(AutoDeckKiaNavGlyphs.refresh(), contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (config.hasRecoveryConfigured) "Reset Key" else "Generate")
                                }
                            }
                        }
                    }

                    // Privacy Protections Card (preserved existing features)
                    Surface(
                        color = palette.panelMid,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Privacy Protections",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                            PrivacyToggleRow(
                                label = "Hide owner & registration details",
                                checked = config.hideOwnerAndRegistration,
                                onCheckedChange = {
                                    onUpdatePrivacyConfig(
                                        config.hiddenVehicleShortcutKeys,
                                        config.hiddenAppPackages,
                                        it,
                                        config.hideVehicleDocuments,
                                        config.hideRecentCallsAndShortcuts
                                    )
                                }
                            )
                            PrivacyToggleRow(
                                label = "Hide vehicle documents & care shortcut",
                                checked = config.hideVehicleDocuments,
                                onCheckedChange = {
                                    onUpdatePrivacyConfig(
                                        config.hiddenVehicleShortcutKeys,
                                        config.hiddenAppPackages,
                                        config.hideOwnerAndRegistration,
                                        it,
                                        config.hideRecentCallsAndShortcuts
                                    )
                                }
                            )
                            PrivacyToggleRow(
                                label = "Hide recent calls & personal shortcuts",
                                checked = config.hideRecentCallsAndShortcuts,
                                onCheckedChange = {
                                    onUpdatePrivacyConfig(
                                        config.hiddenVehicleShortcutKeys,
                                        config.hiddenAppPackages,
                                        config.hideOwnerAndRegistration,
                                        config.hideVehicleDocuments,
                                        it
                                    )
                                }
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Hidden Vehicle Functions (${config.hiddenVehicleShortcutKeys.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.textSecondary
                            )
                            listOf(
                                VehicleShortcutId.PHONE,
                                VehicleShortcutId.VOICE_MEMO,
                                VehicleShortcutId.VEHICLE_CARE,
                                VehicleShortcutId.TRIP_COMPUTER,
                                VehicleShortcutId.WEATHER_CENTRE
                            ).forEach { id ->
                                val isHidden = id.key in config.hiddenVehicleShortcutKeys
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isHidden,
                                        onCheckedChange = { checked ->
                                            val next = if (checked) {
                                                config.hiddenVehicleShortcutKeys + id.key
                                            } else {
                                                config.hiddenVehicleShortcutKeys - id.key
                                            }
                                            onUpdatePrivacyConfig(
                                                next,
                                                config.hiddenAppPackages,
                                                config.hideOwnerAndRegistration,
                                                config.hideVehicleDocuments,
                                                config.hideRecentCallsAndShortcuts
                                            )
                                        }
                                    )
                                    Text(id.defaultTitle, color = palette.textPrimary)
                                }
                            }

                            if (installedApps.isNotEmpty()) {
                                Text(
                                    text = "Hide Sensitive Installed Apps (${config.hiddenAppPackages.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.textSecondary
                                )
                                installedApps.take(6).forEach { app ->
                                    val hidden = app.packageName in config.hiddenAppPackages
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = hidden,
                                            onCheckedChange = { checked ->
                                                val next = if (checked) {
                                                    config.hiddenAppPackages + app.packageName
                                                } else {
                                                    config.hiddenAppPackages - app.packageName
                                                }
                                                onUpdatePrivacyConfig(
                                                    config.hiddenVehicleShortcutKeys,
                                                    next,
                                                    config.hideOwnerAndRegistration,
                                                    config.hideVehicleDocuments,
                                                    config.hideRecentCallsAndShortcuts
                                                )
                                            }
                                        )
                                        Text(app.label, color = palette.textPrimary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Owner-Authenticated Security Attempt History Section
        ValetSecurityHistorySection(
            config = config,
            onVerifyOwnerCredential = onVerifyOwnerCredential,
            onClearHistory = onClearSecurityHistory
        )
    }

    // One-time Recovery Key display dialog (never stored plaintext or shown again)
    oneTimeRecoveryCodeDialog?.let { recoveryCode ->
        AlertDialog(
            onDismissRequest = { oneTimeRecoveryCodeDialog = null },
            icon = {
                Icon(AutoDeckKiaNavGlyphs.shield(filled = true), contentDescription = null, tint = palette.accent)
            },
            title = { Text("Save Your Owner Recovery Key") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Keep this 8-digit key in a safe place away from the car. It lets you bypass temporary lockout and exit Valet Mode if you forget your passkey. It will only be shown once.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Surface(
                        color = palette.panelElevated,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = recoveryCode.chunked(4).joinToString("  "),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 2.sp
                            ),
                            color = palette.textPrimary,
                            modifier = Modifier
                                .padding(vertical = 14.dp, horizontal = 18.dp)
                                .testTag("valet_recovery_code_once")
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        playUiClick()
                        oneTimeRecoveryCodeDialog = null
                    },
                    modifier = Modifier.testTag("valet_recovery_dialog_done")
                ) {
                    Text("I Saved It")
                }
            }
        )
    }
}

@Composable
private fun PrivacyToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textPrimary,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
