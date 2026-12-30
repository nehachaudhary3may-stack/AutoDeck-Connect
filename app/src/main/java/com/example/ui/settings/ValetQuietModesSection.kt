package com.example.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.LauncherPreferences
import com.example.menu.QuietModeConfig
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemPanelCard
import com.example.ui.theme.LocalAutoDeckTheme

/**
 * Separate controls for Valet Mode (PIN-protected privacy) and Quiet Mode
 * (optional click sound muting & non-essential alert reduction while keeping essential
 * vehicle warnings visible).
 */
@Composable
fun ValetQuietModesSection(
    preferences: LauncherPreferences,
    onOpenValetMode: () -> Unit,
    onToggleQuietMode: () -> Unit,
    onUpdateQuietModeConfig: (QuietModeConfig) -> Unit = {},
    onOpenPassengerMode: (() -> Unit)? = null
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val valetActive = preferences.valetModeConfig.isEnabled
    val quietActive = preferences.quietModeConfig.isEnabled

    OemPanelCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_valet_quiet_section"),
        cornerRadius = 16.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Privacy & Cabin Modes",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )

            // Valet Mode Row (separate)
            Surface(
                color = palette.panelElevated.copy(alpha = 0.65f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    1.dp,
                    if (valetActive) palette.warningAmber.copy(alpha = 0.6f) else palette.borderSubtle
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.lock(),
                        contentDescription = null,
                        tint = if (valetActive) palette.warningAmber else palette.iconPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Valet Mode",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = if (valetActive) "Active — PIN required to exit"
                            else "Hide selected personal info & shortcuts with a PIN",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            playUiClick()
                            onOpenValetMode()
                        },
                        border = BorderStroke(1.dp, palette.dividerMuted),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                        modifier = Modifier.testTag("settings_open_valet_mode_button")
                    ) {
                        Text(if (valetActive) "Manage / Exit" else "Configure")
                    }
                }
            }

            // Quiet Mode Row (separate)
            Surface(
                color = palette.panelElevated.copy(alpha = 0.65f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    1.dp,
                    if (quietActive) palette.accent.copy(alpha = 0.6f) else palette.borderSubtle
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.bell(muted = true),
                        contentDescription = null,
                        tint = if (quietActive) palette.accent else palette.iconPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Quiet Mode",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Mute optional clicks & non-essential alerts; essential vehicle warnings remain visible",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Switch(
                        checked = quietActive,
                        onCheckedChange = {
                            playUiClick()
                            onToggleQuietMode()
                        },
                        modifier = Modifier.testTag("settings_quiet_mode_switch")
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 48.dp, end = 14.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val quietCfg = preferences.quietModeConfig
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = androidx.compose.ui.res.stringResource(com.example.R.string.quiet_mute_clicks_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.textPrimary
                            )
                            Text(
                                text = androidx.compose.ui.res.stringResource(com.example.R.string.quiet_mute_clicks_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                        Switch(
                            checked = quietCfg.muteClickSounds,
                            onCheckedChange = {
                                onUpdateQuietModeConfig(quietCfg.copy(muteClickSounds = it))
                            },
                            modifier = Modifier.testTag("settings_quiet_mute_clicks_switch")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = androidx.compose.ui.res.stringResource(com.example.R.string.quiet_suppress_alerts_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.textPrimary
                            )
                            Text(
                                text = androidx.compose.ui.res.stringResource(com.example.R.string.quiet_suppress_alerts_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                        Switch(
                            checked = quietCfg.suppressNonEssentialNotifications,
                            onCheckedChange = {
                                onUpdateQuietModeConfig(quietCfg.copy(suppressNonEssentialNotifications = it))
                            },
                            modifier = Modifier.testTag("settings_quiet_suppress_alerts_switch")
                        )
                    }
                }
            }

            if (onOpenPassengerMode != null) {
                val passengerActive = preferences.passengerModeConfig.isActive
                Surface(
                    color = palette.panelElevated.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(
                        1.dp,
                        if (passengerActive) palette.accent.copy(alpha = 0.65f) else palette.borderSubtle
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaVehicleMediaGlyphs.musicNote(filled = true),
                            contentDescription = null,
                            tint = if (passengerActive) palette.accent else palette.iconPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = androidx.compose.ui.res.stringResource(com.example.R.string.passenger_mode_title),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                            Text(
                                text = androidx.compose.ui.res.stringResource(com.example.R.string.passenger_mode_settings_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                playUiClick()
                                onOpenPassengerMode()
                            },
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                            modifier = Modifier.testTag("settings_open_passenger_mode_button")
                        ) {
                            Text(if (passengerActive) "Open" else "Launch")
                        }
                    }
                }
            }
        }
    }
}
