package com.example.ui.vehiclecare

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.VehicleProfile
import com.example.system.LocalUiSoundFeedback
import com.example.ui.theme.LocalAutoDeckTheme

/**
 * Reusable dialog to choose reminder lead time (7 / 15 / 30 / 45 / 60 days or Custom 1–365)
 * either globally or for an individual vehicle document.
 *
 * Passing [defaultFallbackDays] enables a "Use Default (Nd)" action for per-document overrides.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReminderDaysPickerDialog(
    title: String,
    currentDays: Int,
    defaultFallbackDays: Int? = null,
    onDismiss: () -> Unit,
    onSaveDays: (days: Int?) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    val initialClamped = currentDays.coerceIn(
        VehicleProfile.MIN_EXPIRY_REMINDER_DAYS,
        VehicleProfile.MAX_EXPIRY_REMINDER_DAYS
    )
    var selectedPreset by remember(currentDays) {
        mutableStateOf(
            if (initialClamped in VehicleProfile.REMINDER_DAY_PRESETS) initialClamped else null
        )
    }
    var customText by remember(currentDays) { mutableStateOf(initialClamped.toString()) }
    var validationError by remember { mutableStateOf(false) }

    val parsedDays = customText.trim().toIntOrNull()
    val isValidDays = parsedDays != null &&
        parsedDays in VehicleProfile.MIN_EXPIRY_REMINDER_DAYS..VehicleProfile.MAX_EXPIRY_REMINDER_DAYS

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelElevated,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textPrimary,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                text = stringResource(R.string.settings_expiry_custom_dialog_title, title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VehicleProfile.REMINDER_DAY_PRESETS.forEach { preset ->
                        FilterChip(
                            selected = selectedPreset == preset,
                            onClick = {
                                playUiClick()
                                selectedPreset = preset
                                customText = preset.toString()
                                validationError = false
                            },
                            label = {
                                Text(
                                    text = "${preset}d",
                                    fontWeight = if (selectedPreset == preset) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accent,
                                selectedLabelColor = palette.onAccent
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("reminder_days_preset_$preset")
                        )
                    }
                }

                OutlinedTextField(
                    value = customText,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(3)
                        customText = digits
                        val num = digits.toIntOrNull()
                        selectedPreset = if (num != null && num in VehicleProfile.REMINDER_DAY_PRESETS) num else null
                        validationError = false
                    },
                    label = { Text(stringResource(R.string.settings_expiry_custom_days_label)) },
                    isError = validationError,
                    supportingText = if (validationError) {
                        { Text(stringResource(R.string.settings_expiry_custom_days_error)) }
                    } else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary,
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.borderSubtle,
                        focusedLabelColor = palette.accent,
                        unfocusedLabelColor = palette.textSecondary,
                        cursorColor = palette.accent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reminder_days_custom_input")
                )

                if (defaultFallbackDays != null) {
                    OutlinedButton(
                        onClick = {
                            playUiClick()
                            onSaveDays(null)
                        },
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("reminder_days_use_default_button")
                    ) {
                        Text(
                            text = stringResource(R.string.settings_expiry_use_default, defaultFallbackDays),
                            maxLines = 1
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    playUiClick()
                    if (isValidDays && parsedDays != null) {
                        onSaveDays(parsedDays)
                    } else {
                        validationError = true
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .padding(end = 4.dp)
                    .testTag("reminder_days_save_button")
            ) {
                Text(stringResource(R.string.vehicle_care_save_cta))
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    playUiClick()
                    onDismiss()
                },
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(
                    text = stringResource(R.string.onboarding_btn_cancel),
                    color = palette.textSecondary
                )
            }
        }
    )
}
