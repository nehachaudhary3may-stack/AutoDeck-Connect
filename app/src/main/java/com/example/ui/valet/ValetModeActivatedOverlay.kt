package com.example.ui.valet

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.menu.ValetAuthMode
import com.example.menu.ValetCredentialHasher
import com.example.menu.ValetModeConfig
import com.example.menu.ValetSecurityEngine
import com.example.menu.ValetVerificationResult
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import kotlinx.coroutines.delay

private enum class ValetOverlayStep {
    SHIELD,
    VERIFY_CREDENTIAL,
    VERIFY_RECOVERY
}

/**
 * Full-screen distraction-free Valet Mode Activated privacy overlay.
 *
 * Uses a pure-black / near-black surface, centered shield glyph, clear exit button,
 * absorbs ordinary Back navigation while active, and requires configured owner
 * verification (or Owner Recovery Key) before revealing personal dashboard data.
 */
@Composable
fun ValetModeActivatedOverlay(
    config: ValetModeConfig,
    onAttemptExit: (String) -> ValetVerificationResult,
    onAttemptRecovery: (String) -> ValetVerificationResult,
    modifier: Modifier = Modifier
) {
    val playUiClick = LocalUiSoundFeedback.current
    var step by remember { mutableStateOf(ValetOverlayStep.SHIELD) }
    var credentialInput by remember { mutableStateOf("") }
    var recoveryInput by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var helperMessage by remember { mutableStateOf<String?>(null) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val lockoutRemainingSeconds = config.lockoutState.remainingSeconds(nowMs)

    // Tick live countdown every second while lockout is active
    LaunchedEffect(config.lockoutState.lockoutUntilEpochMs) {
        nowMs = System.currentTimeMillis()
        while (config.lockoutState.isLockedOut(System.currentTimeMillis())) {
            delay(500L)
            nowMs = System.currentTimeMillis()
        }
        nowMs = System.currentTimeMillis()
    }

    // Absorb Back presses on the full-screen privacy shield so navigation cannot bypass Valet Mode
    BackHandler(enabled = true) {
        if (step != ValetOverlayStep.SHIELD) {
            step = ValetOverlayStep.SHIELD
            credentialInput = ""
            recoveryInput = ""
            errorMessage = null
            helperMessage = null
        }
    }

    val isLegacy4Digit = config.credentialEnvelope.isBlank() &&
        config.pinHashHex.isNotBlank() &&
        config.pinSaltHex.isNotBlank()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF040507))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { /* consume background taps so underlying dashboard stays unreachable */ }
            .testTag("valet_activated_overlay"),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = step,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "valet_overlay_step"
        ) { activeStep ->
            when (activeStep) {
                ValetOverlayStep.SHIELD -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 32.dp, vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF0F1218),
                            border = BorderStroke(1.dp, Color(0xFF282D38)),
                            modifier = Modifier.size(104.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = AutoDeckKiaNavGlyphs.shield(filled = true),
                                    contentDescription = "Valet Mode privacy shield active",
                                    tint = Color(0xFFF2F5FA),
                                    modifier = Modifier.size(48.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(28.dp))

                        Text(
                            text = "Valet Mode Activated",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = (-0.4).sp
                            ),
                            color = Color(0xFFF6F8FC),
                            textAlign = TextAlign.Center
                        )

                        Spacer(Modifier.height(10.dp))

                        Text(
                            text = "Your personal information is protected.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color(0xFF9EA7B7),
                            textAlign = TextAlign.Center
                        )

                        if (lockoutRemainingSeconds > 0L) {
                            Spacer(Modifier.height(20.dp))
                            Surface(
                                color = Color(0xFF2A2010),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, Color(0xFFFFC15E).copy(alpha = 0.5f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = AutoDeckKiaVehicleMediaGlyphs.clock(),
                                        contentDescription = "Lockout countdown",
                                        tint = Color(0xFFFFC15E),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Cooldown: ${ValetSecurityEngine.formatCountdown(lockoutRemainingSeconds)}",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                                        color = Color(0xFFFFC15E)
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(36.dp))

                        Button(
                            onClick = {
                                playUiClick()
                                errorMessage = null
                                helperMessage = null
                                credentialInput = ""
                                if (!config.requiresExitVerification || config.authMode == ValetAuthMode.DISABLED) {
                                    onAttemptExit("")
                                } else {
                                    step = ValetOverlayStep.VERIFY_CREDENTIAL
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFF2F5FA),
                                contentColor = Color(0xFF07080B)
                            ),
                            modifier = Modifier
                                .widthIn(min = 240.dp)
                                .height(56.dp)
                                .testTag("valet_overlay_exit_button")
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.unlock(),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Exit Valet Mode",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                }

                ValetOverlayStep.VERIFY_CREDENTIAL -> {
                    val minLen = if (isLegacy4Digit) 4 else config.authMode.minDigits
                    val maxLen = if (isLegacy4Digit) 4 else config.authMode.maxDigits
                    val exactLen = if (isLegacy4Digit) true else config.authMode.exactLength
                    val promptLabel = when {
                        isLegacy4Digit -> "Enter your 4-digit PIN"
                        config.authMode == ValetAuthMode.PIN_6 -> "Enter your 6-digit owner PIN"
                        config.authMode == ValetAuthMode.PIN_14 -> "Enter your 14-digit owner PIN"
                        config.authMode == ValetAuthMode.OWNER_PHONE -> "Enter configured owner phone number"
                        else -> "Enter owner passkey"
                    }

                    Surface(
                        color = Color(0xFF0A0C10),
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, Color(0xFF232730)),
                        modifier = Modifier
                            .padding(20.dp)
                            .widthIn(max = 460.dp)
                            .fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Owner Verification",
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color(0xFFF6F8FC)
                                    )
                                    Text(
                                        text = promptLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF9EA7B7)
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        playUiClick()
                                        credentialInput = ""
                                        errorMessage = null
                                        helperMessage = null
                                        step = ValetOverlayStep.SHIELD
                                    },
                                    border = BorderStroke(1.dp, Color(0xFF2D3340)),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("valet_verify_cancel_button")
                                ) {
                                    Text("Cancel", color = Color(0xFFD5DCE8))
                                }
                            }

                            ValetPinDialPad(
                                value = credentialInput,
                                onValueChange = {
                                    credentialInput = it
                                    errorMessage = null
                                },
                                onConfirm = {
                                    val result = onAttemptExit(credentialInput)
                                    credentialInput = ""
                                    when (result) {
                                        is ValetVerificationResult.Success -> {
                                            errorMessage = null
                                            helperMessage = null
                                            step = ValetOverlayStep.SHIELD
                                        }
                                        is ValetVerificationResult.Failure -> {
                                            if (result.lockoutTriggeredSeconds > 0L) {
                                                errorMessage = "Incorrect credential. Temporary lockout started."
                                                helperMessage = null
                                            } else {
                                                errorMessage = "Incorrect credential. Please try again."
                                                helperMessage = if (config.lockoutConfig.enabled && result.remainingAttemptsBeforeLockout > 0) {
                                                    "${result.remainingAttemptsBeforeLockout} attempt(s) left before cooldown."
                                                } else {
                                                    null
                                                }
                                            }
                                        }
                                        is ValetVerificationResult.LockedOut -> {
                                            errorMessage = "Wait ${ValetSecurityEngine.formatCountdown(result.remainingSeconds)} before trying again."
                                        }
                                    }
                                },
                                minLength = minLen,
                                maxLength = maxLen,
                                exactLength = exactLen,
                                confirmLabel = "Verify & Exit",
                                errorMessage = errorMessage,
                                helperMessage = helperMessage,
                                lockoutRemainingSeconds = lockoutRemainingSeconds,
                                darkSurfaceMode = true
                            )

                            if (config.hasRecoveryConfigured) {
                                TextButton(
                                    onClick = {
                                        playUiClick()
                                        credentialInput = ""
                                        recoveryInput = ""
                                        errorMessage = null
                                        helperMessage = null
                                        step = ValetOverlayStep.VERIFY_RECOVERY
                                    },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("valet_use_recovery_button")
                                ) {
                                    Text(
                                        text = "Use Owner Recovery Key",
                                        color = Color(0xFFB5C2D8),
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }
                }

                ValetOverlayStep.VERIFY_RECOVERY -> {
                    Surface(
                        color = Color(0xFF0A0C10),
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, Color(0xFF232730)),
                        modifier = Modifier
                            .padding(20.dp)
                            .widthIn(max = 460.dp)
                            .fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Owner Recovery Key",
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color(0xFFF6F8FC)
                                    )
                                    Text(
                                        text = "Enter your 8-digit recovery key to reset lockout and exit.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF9EA7B7)
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        playUiClick()
                                        recoveryInput = ""
                                        errorMessage = null
                                        step = ValetOverlayStep.VERIFY_CREDENTIAL
                                    },
                                    border = BorderStroke(1.dp, Color(0xFF2D3340)),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("valet_recovery_back_button")
                                ) {
                                    Text("Back", color = Color(0xFFD5DCE8))
                                }
                            }

                            ValetPinDialPad(
                                value = recoveryInput,
                                onValueChange = {
                                    recoveryInput = it
                                    errorMessage = null
                                },
                                onConfirm = {
                                    val result = onAttemptRecovery(recoveryInput)
                                    recoveryInput = ""
                                    when (result) {
                                        is ValetVerificationResult.Success -> {
                                            errorMessage = null
                                            step = ValetOverlayStep.SHIELD
                                        }
                                        is ValetVerificationResult.Failure -> {
                                            errorMessage = "Invalid recovery key. Please check and retry."
                                        }
                                        is ValetVerificationResult.LockedOut -> {
                                            errorMessage = "Recovery verification unavailable right now."
                                        }
                                    }
                                },
                                minLength = ValetCredentialHasher.RECOVERY_CODE_LENGTH,
                                maxLength = ValetCredentialHasher.RECOVERY_CODE_LENGTH,
                                exactLength = true,
                                confirmLabel = "Recover & Exit",
                                errorMessage = errorMessage,
                                helperMessage = "Recovery bypasses temporary lockout without storing your key.",
                                lockoutRemainingSeconds = 0L,
                                darkSurfaceMode = true
                            )
                        }
                    }
                }
            }
        }
    }
}
