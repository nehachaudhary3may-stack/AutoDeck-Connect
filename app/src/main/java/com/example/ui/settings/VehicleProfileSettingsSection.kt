package com.example.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.VehicleProfile
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemPanelCard
import com.example.ui.onboarding.DocumentExpiryStatusBadge
import com.example.ui.theme.LocalAutoDeckTheme

@Composable
fun VehicleProfileSettingsSection(
    vehicleProfile: VehicleProfile,
    onEditVehicleProfileClick: () -> Unit,
    onResetVehicleProfileClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    var showResetConfirmation by remember { mutableStateOf(false) }

    OemPanelCard(
        cornerRadius = 16.dp,
        modifier = modifier.testTag("settings_vehicle_profile_section")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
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
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.car(),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = stringResource(R.string.settings_section_vehicle_profile),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    color = if (vehicleProfile.isConfigured) {
                        palette.statusGreen.copy(alpha = 0.16f)
                    } else {
                        palette.warningAmber.copy(alpha = 0.16f)
                    },
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(
                        1.dp,
                        if (vehicleProfile.isConfigured) {
                            palette.statusGreen.copy(alpha = 0.55f)
                        } else {
                            palette.warningAmber.copy(alpha = 0.55f)
                        }
                    )
                ) {
                    Text(
                        text = stringResource(
                            if (vehicleProfile.isConfigured) {
                                R.string.settings_vehicle_profile_configured
                            } else {
                                R.string.settings_vehicle_profile_unconfigured
                            }
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (vehicleProfile.isConfigured) palette.statusGreen else palette.warningAmber,
                        modifier = Modifier
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                            .testTag("settings_vehicle_profile_status")
                    )
                }
            }

            Surface(
                color = palette.panelElevated.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = vehicleProfile.displayVehicleTitle,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    val notProvided = stringResource(R.string.onboarding_not_provided)
                    ProfileSummaryRow(
                        label = stringResource(R.string.onboarding_driver_name_label),
                        value = vehicleProfile.driverName.ifBlank { notProvided }
                    )
                    ProfileSummaryRow(
                        label = stringResource(R.string.onboarding_reg_number_label),
                        value = buildString {
                            append(vehicleProfile.registrationNumber.ifBlank { notProvided })
                            val rtoParts = listOf(
                                vehicleProfile.rtoRegistrationCode,
                                vehicleProfile.rtoRegistrationCity
                            ).filter { it.isNotBlank() }
                            if (rtoParts.isNotEmpty()) {
                                append(" (${rtoParts.joinToString(" • ")})")
                            }
                        }
                    )
                    ProfileSummaryRow(
                        label = stringResource(R.string.onboarding_colour_label),
                        value = buildString {
                            append(vehicleProfile.vehicleColour.ifBlank { notProvided })
                            append(" • ${vehicleProfile.fuelType.label}")
                            if (vehicleProfile.manufacturingYear.isNotBlank()) {
                                append(" • ${vehicleProfile.manufacturingYear}")
                            }
                        }
                    )

                    if (vehicleProfile.pucExpiryDate.isNotBlank() ||
                        vehicleProfile.insuranceExpiryDate.isNotBlank() ||
                        vehicleProfile.rcFitnessExpiryDate.isNotBlank() ||
                        vehicleProfile.sanitizedCustomDocuments.isNotEmpty()
                    ) {
                        HorizontalDivider(
                            color = palette.borderSubtle,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }

                    if (vehicleProfile.pucExpiryDate.isNotBlank()) {
                        DocumentSummaryRow(
                            label = stringResource(R.string.onboarding_puc_expiry_label),
                            dateText = vehicleProfile.pucExpiryDate
                        )
                    }
                    if (vehicleProfile.insuranceExpiryDate.isNotBlank()) {
                        DocumentSummaryRow(
                            label = stringResource(R.string.onboarding_insurance_expiry_label),
                            dateText = vehicleProfile.insuranceExpiryDate
                        )
                    }
                    if (vehicleProfile.rcInformation.isNotBlank()) {
                        ProfileSummaryRow(
                            label = stringResource(R.string.onboarding_rc_info_label),
                            value = vehicleProfile.rcInformation
                        )
                    }
                    if (vehicleProfile.rcFitnessExpiryDate.isNotBlank()) {
                        DocumentSummaryRow(
                            label = stringResource(R.string.onboarding_rc_fitness_expiry_label),
                            dateText = vehicleProfile.rcFitnessExpiryDate
                        )
                    }
                    vehicleProfile.sanitizedCustomDocuments.forEach { doc ->
                        DocumentSummaryRow(
                            label = doc.documentName.ifBlank {
                                stringResource(R.string.onboarding_custom_doc_name_label)
                            },
                            dateText = doc.expiryDate.ifBlank { notProvided }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        playUiClick()
                        onEditVehicleProfileClick()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("settings_vehicle_edit_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.edit(),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.settings_vehicle_edit_button),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = {
                        playUiClick()
                        showResetConfirmation = true
                    },
                    border = BorderStroke(1.dp, palette.errorCoral.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.errorCoral),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("settings_vehicle_reset_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.restore(),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.settings_vehicle_reset_button),
                        maxLines = 1
                    )
                }
            }
        }
    }

    if (showResetConfirmation) {
        AlertDialog(
            onDismissRequest = { showResetConfirmation = false },
            containerColor = palette.panelMid,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = {
                Text(text = stringResource(R.string.settings_vehicle_reset_dialog_title))
            },
            text = {
                Text(text = stringResource(R.string.settings_vehicle_reset_dialog_body))
            },
            confirmButton = {
                Button(
                    onClick = {
                        playUiClick()
                        showResetConfirmation = false
                        onResetVehicleProfileClick()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.errorCoral,
                        contentColor = palette.onAccent
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("settings_vehicle_reset_confirm_button")
                ) {
                    Text(text = stringResource(R.string.settings_vehicle_reset_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        playUiClick()
                        showResetConfirmation = false
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("settings_vehicle_reset_cancel_button")
                ) {
                    Text(text = stringResource(R.string.settings_vehicle_reset_cancel))
                }
            }
        )
    }
}

@Composable
private fun ProfileSummaryRow(
    label: String,
    value: String
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
            modifier = Modifier.weight(0.42f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = palette.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(0.58f)
        )
    }
}

@Composable
private fun DocumentSummaryRow(
    label: String,
    dateText: String
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
            modifier = Modifier.weight(0.45f)
        )
        Row(
            modifier = Modifier.weight(0.55f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = dateText,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = palette.textPrimary
            )
            DocumentExpiryStatusBadge(dateText = dateText)
        }
    }
}
