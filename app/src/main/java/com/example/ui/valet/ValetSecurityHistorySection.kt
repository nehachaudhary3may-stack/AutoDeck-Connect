package com.example.ui.valet

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.menu.ValetAuthMode
import com.example.menu.ValetModeConfig
import com.example.menu.ValetSecurityAttemptEntry
import com.example.menu.ValetSecurityEngine
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Owner-authenticated Security Attempt History section for Valet Mode.
 * Never displays entered PIN digits, phone numbers, or recovery codes.
 */
@Composable
fun ValetSecurityHistorySection(
    config: ValetModeConfig,
    onVerifyOwnerCredential: (String) -> Boolean,
    onClearHistory: (String) -> Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    val requiresAuth = config.requiresExitVerification
    var isUnlocked by remember(config.credentialEnvelope, config.pinHashHex, config.authMode) {
        mutableStateOf(!requiresAuth)
    }
    var verifiedCredentialMemory by remember { mutableStateOf("") }
    var showUnlockPad by remember { mutableStateOf(false) }
    var unlockInput by remember { mutableStateOf("") }
    var unlockError by remember { mutableStateOf<String?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    val history = config.securityHistory
    val nowMs = System.currentTimeMillis()
    val lockoutSec = config.lockoutState.remainingSeconds(nowMs)

    val isLegacy4Digit = config.credentialEnvelope.isBlank() &&
        config.pinHashHex.isNotBlank() &&
        config.pinSaltHex.isNotBlank()
    val minLen = if (isLegacy4Digit) 4 else config.authMode.minDigits
    val maxLen = if (isLegacy4Digit) 4 else config.authMode.maxDigits
    val exactLen = if (isLegacy4Digit) true else config.authMode.exactLength

    Surface(
        color = palette.panelMid,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .testTag("valet_history_card")
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.history(),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "Valet Security History",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Records attempt timestamps & outcomes only — never passkeys.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
                if (isUnlocked && requiresAuth) {
                    OutlinedButton(
                        onClick = {
                            playUiClick()
                            isUnlocked = false
                            verifiedCredentialMemory = ""
                            showUnlockPad = false
                            statusBanner = null
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("valet_history_lock_button")
                    ) {
                        Icon(AutoDeckKiaNavGlyphs.lock(), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Lock")
                    }
                }
            }

            if (!isUnlocked) {
                Surface(
                    color = palette.panelElevated,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (!showUnlockPad) {
                            Text(
                                text = "Owner authentication is required to view or clear Security History.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                            Button(
                                onClick = {
                                    playUiClick()
                                    unlockInput = ""
                                    unlockError = null
                                    showUnlockPad = true
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.accent,
                                    contentColor = palette.onAccent
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("valet_history_unlock_button")
                            ) {
                                Icon(AutoDeckKiaNavGlyphs.unlock(), contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Authenticate to View")
                            }
                        } else {
                            ValetPinDialPad(
                                value = unlockInput,
                                onValueChange = {
                                    unlockInput = it
                                    unlockError = null
                                },
                                onConfirm = {
                                    if (onVerifyOwnerCredential(unlockInput)) {
                                        verifiedCredentialMemory = unlockInput
                                        unlockInput = ""
                                        unlockError = null
                                        showUnlockPad = false
                                        isUnlocked = true
                                        statusBanner = null
                                    } else {
                                        unlockInput = ""
                                        unlockError = "Verification failed. Please try again."
                                    }
                                },
                                minLength = minLen,
                                maxLength = maxLen,
                                exactLength = exactLen,
                                confirmLabel = "Unlock History",
                                errorMessage = unlockError,
                                helperMessage = if (config.authMode == ValetAuthMode.OWNER_PHONE) {
                                    "Enter configured owner phone number"
                                } else {
                                    "Enter your owner PIN"
                                },
                                darkSurfaceMode = false
                            )
                            TextButton(
                                onClick = {
                                    playUiClick()
                                    unlockInput = ""
                                    unlockError = null
                                    showUnlockPad = false
                                },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Cancel", color = palette.textSecondary)
                            }
                        }
                    }
                }
            } else {
                // Summary KPI row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HistoryMetricChip(
                        label = "Total Attempts",
                        value = history.totalAttempts.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    HistoryMetricChip(
                        label = "Failed",
                        value = history.failedAttempts.toString(),
                        accent = if (history.failedAttempts > 0) palette.errorCoral else palette.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    HistoryMetricChip(
                        label = "Successful Exits",
                        value = history.successfulExits.toString(),
                        accent = if (history.successfulExits > 0) palette.accent else palette.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    HistoryMetricChip(
                        label = "Lockout",
                        value = if (lockoutSec > 0L) ValetSecurityEngine.formatCountdown(lockoutSec) else "Ready",
                        accent = if (lockoutSec > 0L) palette.warningAmber else palette.textSecondary,
                        modifier = Modifier.weight(1f)
                    )
                }

                statusBanner?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.accent
                    )
                }

                if (history.entries.isEmpty()) {
                    Text(
                        text = "No exit attempts have been recorded yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        history.entries.take(20).forEachIndexed { idx, entry ->
                            HistoryAttemptRow(entry = entry)
                            if (idx < minOf(history.entries.lastIndex, 19)) {
                                HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.6f))
                            }
                        }
                    }
                }

                if (history.entries.isNotEmpty() || history.totalAttempts > 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        OutlinedButton(
                            onClick = {
                                playUiClick()
                                showClearConfirm = true
                            },
                            border = BorderStroke(1.dp, palette.errorCoral.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("valet_history_clear_button")
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.delete(),
                                contentDescription = null,
                                tint = palette.errorCoral,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Clear History", color = palette.errorCoral)
                        }
                    }
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear Security History?") },
            text = {
                Text("This permanently clears recorded Valet Mode exit attempts and counters from this head unit.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        playUiClick()
                        val cleared = onClearHistory(verifiedCredentialMemory)
                        showClearConfirm = false
                        statusBanner = if (cleared) {
                            "Security history cleared."
                        } else {
                            "Re-authentication required to clear history."
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.errorCoral,
                        contentColor = palette.onAccent
                    ),
                    modifier = Modifier.testTag("valet_history_confirm_clear_button")
                ) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun HistoryMetricChip(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        color = palette.panelElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = accent ?: palette.textPrimary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
        }
    }
}

@Composable
private fun HistoryAttemptRow(entry: ValetSecurityAttemptEntry) {
    val palette = LocalAutoDeckTheme.current
    val formattedTime = remember(entry.timestampEpochMs) {
        if (entry.timestampEpochMs <= 0L) "Unknown time"
        else SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(entry.timestampEpochMs))
    }
    val outcomeTint = when {
        entry.outcome.isSuccess -> palette.accent
        entry.lockoutActive -> palette.warningAmber
        else -> palette.errorCoral
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Attempt #${entry.attemptNumber} · ${entry.outcome.displayLabel}",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = outcomeTint
            )
            Text(
                text = formattedTime + if (entry.lockoutActive) " · Lockout active" else "",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
        Text(
            text = "Fail: ${entry.failedAttemptsAfter} / Tot: ${entry.totalAttemptsAfter}",
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary
        )
    }
}
