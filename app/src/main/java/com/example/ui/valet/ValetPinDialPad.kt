package com.example.ui.valet

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.menu.ValetSecurityEngine
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.theme.LocalAutoDeckTheme

/**
 * Reusable OEM automotive numeric dial pad for Valet Mode passkey setup,
 * exit verification, security history unlock, and owner recovery key entry.
 *
 * Always renders hidden dots — never displays entered digits or phone numbers.
 */
@Composable
fun ValetPinDialPad(
    value: String,
    onValueChange: (String) -> Unit,
    onConfirm: () -> Unit,
    minLength: Int,
    maxLength: Int,
    exactLength: Boolean,
    confirmLabel: String = "Confirm",
    errorMessage: String? = null,
    helperMessage: String? = null,
    lockoutRemainingSeconds: Long = 0L,
    darkSurfaceMode: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    val isLockedOut = lockoutRemainingSeconds > 0L
    val canConfirm = !isLockedOut && if (exactLength) {
        value.length == maxLength
    } else {
        value.length in minLength..maxLength
    }

    val keyBg = if (darkSurfaceMode) Color(0xFF14161B) else palette.panelElevated
    val keyBorder = if (darkSurfaceMode) Color(0xFF282C35) else palette.borderSubtle
    val keyText = if (darkSurfaceMode) Color(0xFFF3F5F8) else palette.textPrimary
    val mutedText = if (darkSurfaceMode) Color(0xFF9EA6B5) else palette.textSecondary
    val accentColor = if (darkSurfaceMode) Color(0xFFE5EAF2) else palette.accent
    val onAccentColor = if (darkSurfaceMode) Color(0xFF0A0B0E) else palette.onAccent
    val errorColor = if (darkSurfaceMode) Color(0xFFFF7A7A) else palette.errorCoral
    val warningColor = if (darkSurfaceMode) Color(0xFFFFC15E) else palette.warningAmber

    val totalDots = if (exactLength && maxLength in 1..14) maxLength else maxOf(value.length, minLength).coerceAtMost(15)
    val dotSize = if (totalDots > 10) 10.dp else 13.dp
    val dotSpacing = if (totalDots > 10) 6.dp else 10.dp

    Column(
        modifier = modifier
            .widthIn(max = 420.dp)
            .fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Hidden dot indicator row (zero digit exposure)
        Surface(
            color = if (darkSurfaceMode) Color(0xFF0D0F13) else palette.panelMid,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(
                1.dp,
                when {
                    errorMessage != null -> errorColor.copy(alpha = 0.7f)
                    isLockedOut -> warningColor.copy(alpha = 0.7f)
                    else -> keyBorder
                }
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("valet_pin_dots")
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                if (totalDots == 0) {
                    Text(
                        text = "No passkey required",
                        style = MaterialTheme.typography.bodyMedium,
                        color = mutedText
                    )
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(dotSpacing),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (i in 0 until totalDots) {
                            val filled = i < value.length
                            Box(
                                modifier = Modifier
                                    .size(dotSize)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            filled -> accentColor
                                            else -> mutedText.copy(alpha = 0.25f)
                                        }
                                    )
                            )
                        }
                    }
                }
            }
        }

        // Status / Lockout / Error line
        when {
            isLockedOut -> {
                Surface(
                    color = warningColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, warningColor.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("valet_lockout_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.lock(),
                            contentDescription = "Temporarily locked",
                            tint = warningColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Too many attempts. Try again in ${ValetSecurityEngine.formatCountdown(lockoutRemainingSeconds)}.",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = warningColor,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
            errorMessage != null -> {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = errorColor,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("valet_pin_error")
                )
            }
            helperMessage != null -> {
                Text(
                    text = helperMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = mutedText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Numeric keypad grid (1-9, Clear, 0, Backspace)
        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9")
        )
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                row.forEach { digit ->
                    DialPadKey(
                        label = digit,
                        enabled = !isLockedOut && value.length < maxLength,
                        containerColor = keyBg,
                        borderColor = keyBorder,
                        contentColor = keyText,
                        onClick = {
                            playUiClick()
                            if (value.length < maxLength) {
                                onValueChange(value + digit)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("valet_key_$digit")
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DialPadKey(
                label = "Clear",
                enabled = !isLockedOut && value.isNotEmpty(),
                containerColor = keyBg,
                borderColor = keyBorder,
                contentColor = mutedText,
                isSecondaryText = true,
                onClick = {
                    playUiClick()
                    onValueChange("")
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("valet_key_clear")
            )
            DialPadKey(
                label = "0",
                enabled = !isLockedOut && value.length < maxLength,
                containerColor = keyBg,
                borderColor = keyBorder,
                contentColor = keyText,
                onClick = {
                    playUiClick()
                    if (value.length < maxLength) {
                        onValueChange(value + "0")
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("valet_key_0")
            )
            Surface(
                onClick = {
                    playUiClick()
                    if (value.isNotEmpty()) {
                        onValueChange(value.dropLast(1))
                    }
                },
                enabled = !isLockedOut && value.isNotEmpty(),
                shape = RoundedCornerShape(14.dp),
                color = keyBg.copy(alpha = if (!isLockedOut && value.isNotEmpty()) 1f else 0.45f),
                border = BorderStroke(1.dp, keyBorder),
                modifier = Modifier
                    .weight(1f)
                    .height(56.dp)
                    .testTag("valet_key_backspace")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.backspace(),
                        contentDescription = "Backspace",
                        tint = if (!isLockedOut && value.isNotEmpty()) keyText else mutedText.copy(alpha = 0.45f),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // Confirm action button
        Button(
            onClick = {
                playUiClick()
                onConfirm()
            },
            enabled = canConfirm,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = accentColor,
                contentColor = onAccentColor,
                disabledContainerColor = keyBg,
                disabledContentColor = mutedText.copy(alpha = 0.5f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("valet_key_confirm")
        ) {
            Icon(
                imageVector = AutoDeckKiaNavGlyphs.check(),
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = confirmLabel,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
            )
        }
    }
}

@Composable
private fun DialPadKey(
    label: String,
    enabled: Boolean,
    containerColor: Color,
    borderColor: Color,
    contentColor: Color,
    isSecondaryText: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        color = containerColor.copy(alpha = if (enabled) 1f else 0.5f),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.height(56.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = if (isSecondaryText) {
                    MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium)
                } else {
                    MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = 22.sp
                    )
                },
                color = contentColor.copy(alpha = if (enabled) 1f else 0.45f)
            )
        }
    }
}
