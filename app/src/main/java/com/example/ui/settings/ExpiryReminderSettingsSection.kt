package com.example.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.VehicleProfile
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemPanelCard
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.vehiclecare.ReminderDaysPickerDialog

/**
 * Customizable Vehicle Document Expiry Reminder settings card inside AutoDeck Settings.
 *
 * Supports:
 * - Global enable/disable switch
 * - Default lead time presets (7, 15, 30, 45, 60 days) + Custom (1–365 days)
 * - Per-document overrides (Vehicle Insurance, PUC Certificate, Fitness Certificate, Custom docs)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExpiryReminderSettingsSection(
    vehicleProfile: VehicleProfile,
    onGlobalEnabledChange: (Boolean) -> Unit,
    onDefaultReminderDaysChange: (Int) -> Unit,
    onDocumentReminderDaysChange: (documentId: String, days: Int?) -> Unit,
    onOpenDrivingReminderCentre: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    var showDefaultCustomDialog by remember { mutableStateOf(false) }
    var docOverrideTarget by remember { mutableStateOf<Pair<String, String>?>(null) }

    val defaultDays = vehicleProfile.defaultReminderDaysBefore
    val isGlobalEnabled = vehicleProfile.globalExpiryRemindersEnabled
    val isCustomDefault = defaultDays !in VehicleProfile.REMINDER_DAY_PRESETS

    val trackedDocs = remember(vehicleProfile) {
        listOf(
            "doc_insurance" to "Vehicle Insurance",
            "doc_puc" to "PUC Certificate",
            "doc_rc_fitness" to "Fitness Certificate"
        ) + vehicleProfile.customDocuments.map { doc ->
            "doc_custom_${doc.id}" to doc.documentName.ifBlank { "Custom Document" }
        }
    }

    OemPanelCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_expiry_reminders_section"),
        cornerRadius = 16.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (isGlobalEnabled) AutoDeckKiaVehicleMediaGlyphs.bell(muted = false) else AutoDeckKiaVehicleMediaGlyphs.bell(muted = true),
                    contentDescription = null,
                    tint = if (isGlobalEnabled) palette.accent else palette.textSecondary,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = stringResource(R.string.settings_section_expiry_reminders),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
            }

            if (onOpenDrivingReminderCentre != null) {
                androidx.compose.material3.OutlinedButton(
                    onClick = {
                        playUiClick()
                        onOpenDrivingReminderCentre()
                    },
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("settings_open_driving_reminders_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.clock(),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.driving_reminder_open_centre),
                        color = palette.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Global Enable / Disable toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_expiry_reminders_toggle_title),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = palette.textPrimary
                    )
                    Text(
                        text = stringResource(R.string.settings_expiry_reminders_toggle_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(
                    checked = isGlobalEnabled,
                    onCheckedChange = {
                        playUiClick()
                        onGlobalEnabledChange(it)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = palette.onAccent,
                        checkedTrackColor = palette.accent,
                        uncheckedThumbColor = palette.textSecondary,
                        uncheckedTrackColor = palette.panelElevated
                    ),
                    modifier = Modifier.testTag("settings_expiry_reminders_toggle")
                )
            }

            HorizontalDivider(color = palette.borderSubtle)

            // Default Reminder Lead Time presets (7 / 15 / 30 / 45 / 60 / Custom)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.settings_expiry_default_lead_title),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = if (isGlobalEnabled) palette.textPrimary else palette.textSecondary
                )
                Text(
                    text = stringResource(R.string.settings_expiry_default_lead_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VehicleProfile.REMINDER_DAY_PRESETS.forEach { preset ->
                        FilterChip(
                            selected = defaultDays == preset,
                            enabled = isGlobalEnabled,
                            onClick = {
                                playUiClick()
                                onDefaultReminderDaysChange(preset)
                            },
                            label = {
                                Text(
                                    text = "${preset}d",
                                    fontWeight = if (defaultDays == preset) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accent,
                                selectedLabelColor = palette.onAccent
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("settings_expiry_preset_$preset")
                        )
                    }

                    FilterChip(
                        selected = isCustomDefault,
                        enabled = isGlobalEnabled,
                        onClick = {
                            playUiClick()
                            showDefaultCustomDialog = true
                        },
                        label = {
                            Text(
                                text = if (isCustomDefault) {
                                    "${defaultDays}d (${stringResource(R.string.settings_expiry_custom_chip)})"
                                } else {
                                    stringResource(R.string.settings_expiry_custom_chip)
                                },
                                fontWeight = if (isCustomDefault) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accent,
                            selectedLabelColor = palette.onAccent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("settings_expiry_preset_custom")
                    )
                }
            }

            HorizontalDivider(color = palette.borderSubtle)

            // Per-document overrides
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.settings_expiry_per_doc_title),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = if (isGlobalEnabled) palette.textPrimary else palette.textSecondary
                )
                Text(
                    text = stringResource(R.string.settings_expiry_per_doc_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )

                trackedDocs.forEach { (docId, docTitle) ->
                    val overrideDays = vehicleProfile.documentReminderDaysOverrides[docId]
                    val effectiveDays = vehicleProfile.reminderDaysFor(docId)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.panelElevated.copy(alpha = if (isGlobalEnabled) 0.65f else 0.35f))
                            .border(BorderStroke(1.dp, palette.borderSubtle), RoundedCornerShape(10.dp))
                            .clickable(enabled = isGlobalEnabled) {
                                playUiClick()
                                docOverrideTarget = docId to docTitle
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("settings_expiry_doc_row_$docId"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = docTitle,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = if (isGlobalEnabled) palette.textPrimary else palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (overrideDays != null) {
                                    stringResource(R.string.settings_expiry_override_badge, effectiveDays)
                                } else {
                                    stringResource(R.string.settings_expiry_default_badge, effectiveDays)
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (overrideDays != null && isGlobalEnabled) palette.accent else palette.textSecondary
                            )
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.calendar(),
                                contentDescription = null,
                                tint = if (isGlobalEnabled) palette.accent else palette.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDefaultCustomDialog) {
        ReminderDaysPickerDialog(
            title = stringResource(R.string.settings_expiry_default_lead_title),
            currentDays = defaultDays,
            defaultFallbackDays = null,
            onDismiss = { showDefaultCustomDialog = false },
            onSaveDays = { chosen ->
                if (chosen != null) {
                    onDefaultReminderDaysChange(chosen)
                }
                showDefaultCustomDialog = false
            }
        )
    }

    docOverrideTarget?.let { (docId, docTitle) ->
        ReminderDaysPickerDialog(
            title = docTitle,
            currentDays = vehicleProfile.reminderDaysFor(docId),
            defaultFallbackDays = defaultDays,
            onDismiss = { docOverrideTarget = null },
            onSaveDays = { chosen ->
                onDocumentReminderDaysChange(docId, chosen)
                docOverrideTarget = null
            }
        )
    }
}
