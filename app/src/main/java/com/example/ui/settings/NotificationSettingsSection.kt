package com.example.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.LauncherPreferences
import com.example.launcher.InstalledApp
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemPanelCard
import com.example.ui.notifications.NotificationAppFilterDialog
import com.example.ui.theme.LocalAutoDeckTheme

/**
 * Dedicated Smart Notification Panel settings card inside AutoDeck Settings.
 */
@Composable
fun NotificationSettingsSection(
    preferences: LauncherPreferences,
    hasNotificationAccess: Boolean,
    installedApps: List<InstalledApp>,
    onEnabledChange: (Boolean) -> Unit,
    onHideSensitiveChange: (Boolean) -> Unit,
    onUpdateAppFilter: (allowAll: Boolean, allowedPackages: Set<String>) -> Unit,
    onOpenNotificationAccessSettings: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    var showAppFilterDialog by remember { mutableStateOf(false) }

    OemPanelCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_smart_notifications_section"),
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
                    imageVector = Icons.Rounded.Notifications,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = stringResource(R.string.settings_section_notifications),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
            }

            // Enable / Disable Panel
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_notifications_enable_title),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = palette.textPrimary
                    )
                    Text(
                        text = stringResource(R.string.settings_notifications_enable_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(
                    checked = preferences.notificationPanelEnabled,
                    onCheckedChange = {
                        playUiClick()
                        onEnabledChange(it)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = palette.onAccent,
                        checkedTrackColor = palette.accent,
                        uncheckedThumbColor = palette.textSecondary,
                        uncheckedTrackColor = palette.panelElevated
                    ),
                    modifier = Modifier.testTag("settings_notifications_enable_switch")
                )
            }

            // Hide Sensitive Notification Previews
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_notifications_hide_sensitive_title),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = palette.textPrimary
                    )
                    Text(
                        text = stringResource(R.string.settings_notifications_hide_sensitive_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(
                    checked = preferences.hideSensitiveNotificationPreviews,
                    onCheckedChange = {
                        playUiClick()
                        onHideSensitiveChange(it)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = palette.onAccent,
                        checkedTrackColor = palette.accent,
                        uncheckedThumbColor = palette.textSecondary,
                        uncheckedTrackColor = palette.panelElevated
                    ),
                    modifier = Modifier.testTag("settings_notifications_privacy_switch")
                )
            }

            HorizontalDivider(color = palette.borderSubtle)

            // Notification Access permission status + explicit Settings button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.panelElevated.copy(alpha = 0.65f))
                    .border(1.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (hasNotificationAccess) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = if (hasNotificationAccess) palette.statusGreen else palette.warningAmber,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(
                            if (hasNotificationAccess) {
                                R.string.settings_notifications_access_granted
                            } else {
                                R.string.settings_notifications_access_required
                            }
                        ),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = palette.textPrimary
                    )
                    Text(
                        text = stringResource(R.string.notifications_permission_explanation),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        playUiClick()
                        onOpenNotificationAccessSettings()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("settings_notifications_access_button")
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.notifications_open_access_settings), maxLines = 1)
                }

                OutlinedButton(
                    onClick = {
                        playUiClick()
                        showAppFilterDialog = true
                    },
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("settings_notifications_choose_apps_button")
                ) {
                    Icon(Icons.Rounded.FilterList, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    val filterLabel = if (preferences.notificationFilterAllApps) {
                        stringResource(R.string.settings_notifications_apps_all)
                    } else {
                        stringResource(
                            R.string.settings_notifications_apps_count,
                            preferences.notificationAllowedPackages.size
                        )
                    }
                    Text(filterLabel, maxLines = 1)
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Security,
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = stringResource(R.string.notifications_local_privacy_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }
    }

    if (showAppFilterDialog) {
        NotificationAppFilterDialog(
            installedApps = installedApps,
            allowAllApps = preferences.notificationFilterAllApps,
            allowedPackages = preferences.notificationAllowedPackages,
            onDismiss = { showAppFilterDialog = false },
            onSave = { allowAll, selected ->
                onUpdateAppFilter(allowAll, selected)
                showAppFilterDialog = false
            }
        )
    }
}
