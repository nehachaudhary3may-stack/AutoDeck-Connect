package com.example.ui.reminders

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DocumentExpiryStatus
import com.example.reminders.DueDocumentReminderNotification
import com.example.system.LocalUiSoundFeedback
import com.example.ui.theme.LocalAutoDeckTheme

/**
 * Visible in-launcher vehicle document expiry alert overlay.
 *
 * Appears automatically over the launcher whenever AutoDeck opens or resumes with one or more
 * due documents (Expiring Soon, Expires Today, or Expired) that are not temporarily snoozed —
 * even if the user never opens Car Information and even if Android OS notification permissions
 * are denied or restricted.
 */
@Composable
fun VehicleExpiryAlertOverlay(
    alerts: List<DueDocumentReminderNotification>,
    visible: Boolean,
    hasNotificationPermission: Boolean,
    notificationsBlockedBySystem: Boolean,
    onViewDocument: (DueDocumentReminderNotification) -> Unit,
    onRemindMeLater: (DueDocumentReminderNotification) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val activeAlert = alerts.firstOrNull()

    AnimatedVisibility(
        visible = visible && activeAlert != null,
        enter = fadeIn() + scaleIn(initialScale = 0.94f),
        exit = fadeOut() + scaleOut(targetScale = 0.96f),
        modifier = modifier
    ) {
        val alert = activeAlert ?: return@AnimatedVisibility
        val statusColor = when (alert.expiryStatus) {
            DocumentExpiryStatus.EXPIRED -> palette.errorCoral
            DocumentExpiryStatus.EXPIRES_TODAY -> palette.errorCoral
            DocumentExpiryStatus.EXPIRING_SOON -> palette.warningAmber
            else -> palette.accent
        }
        val statusBadgeText = when (alert.expiryStatus) {
            DocumentExpiryStatus.EXPIRED -> stringResource(R.string.doc_status_expired).uppercase()
            DocumentExpiryStatus.EXPIRES_TODAY -> stringResource(R.string.doc_status_expires_today).uppercase()
            DocumentExpiryStatus.EXPIRING_SOON -> stringResource(R.string.doc_status_expiring_soon).uppercase()
            else -> stringResource(R.string.doc_status_valid).uppercase()
        }

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.56f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { /* Keep modal focus until user picks View Document or Remind Me Later */ }
                    )
                    .testTag("expiry_alert_overlay_backdrop")
            )
            Surface(
                color = palette.panelMid,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.5.dp, statusColor.copy(alpha = 0.72f)),
                tonalElevation = 10.dp,
                shadowElevation = 18.dp,
                modifier = Modifier
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .testTag("expiry_alert_overlay_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Header row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(statusColor.copy(alpha = 0.16f))
                                .border(BorderStroke(1.dp, statusColor.copy(alpha = 0.5f)), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.warning(),
                                contentDescription = null,
                                tint = statusColor,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.expiry_alert_header),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = statusColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = alert.documentTitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(statusColor.copy(alpha = 0.18f))
                                .border(BorderStroke(1.dp, statusColor.copy(alpha = 0.6f)), RoundedCornerShape(8.dp))
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                                .testTag("expiry_alert_status_badge")
                        ) {
                            Text(
                                text = statusBadgeText,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = statusColor,
                                maxLines = 1
                            )
                        }
                    }

                    // Main alert details
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.panelElevated.copy(alpha = 0.66f))
                            .border(BorderStroke(1.dp, palette.borderSubtle), RoundedCornerShape(14.dp))
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = alert.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.textPrimary,
                            modifier = Modifier.testTag("expiry_alert_headline")
                        )
                        Text(
                            text = "Expiry date: ${alert.readableExpiryDate}.",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.textPrimary,
                            modifier = Modifier.testTag("expiry_alert_expiry_date")
                        )
                        Text(
                            text = alert.daysSummaryText,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = statusColor,
                            modifier = Modifier.testTag("expiry_alert_days_summary")
                        )
                        Text(
                            text = stringResource(R.string.expiry_alert_please_renew),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }

                    if (alerts.size > 1) {
                        Text(
                            text = stringResource(R.string.expiry_alert_more_count, alerts.size - 1),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.accent,
                            modifier = Modifier.testTag("expiry_alert_more_count")
                        )
                    }

                    // Honest notification permission guidance (never fail silently)
                    if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        NotificationGuidanceBanner(
                            message = stringResource(R.string.expiry_alert_permission_hint),
                            actionLabel = stringResource(R.string.expiry_alert_action_enable_notifications),
                            onAction = {
                                playUiClick()
                                onRequestNotificationPermission()
                            },
                            testTag = "expiry_alert_enable_perm_button"
                        )
                    } else if (notificationsBlockedBySystem) {
                        NotificationGuidanceBanner(
                            message = stringResource(R.string.expiry_alert_system_blocked_hint),
                            actionLabel = stringResource(R.string.expiry_alert_action_enable_notifications),
                            onAction = {
                                playUiClick()
                                onOpenNotificationSettings()
                            },
                            testTag = "expiry_alert_open_settings_button"
                        )
                    }

                    // Action buttons: Remind Me Later & View Document
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                playUiClick()
                                onRemindMeLater(alert)
                            },
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("expiry_alert_remind_later_button")
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaVehicleMediaGlyphs.clock(),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.expiry_alert_action_later),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Button(
                            onClick = {
                                playUiClick()
                                onViewDocument(alert)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = statusColor,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("expiry_alert_view_document_button")
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.externalOpen(),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.expiry_alert_action_view),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationGuidanceBanner(
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
    testTag: String
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(palette.warningAmber.copy(alpha = 0.12f))
            .border(BorderStroke(1.dp, palette.warningAmber.copy(alpha = 0.35f)), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = AutoDeckKiaVehicleMediaGlyphs.bell(muted = false),
            contentDescription = null,
            tint = palette.warningAmber,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = message,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
            modifier = Modifier.weight(1f)
        )
        TextButton(
            onClick = onAction,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag(testTag)
        ) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = palette.warningAmber,
                maxLines = 1
            )
        }
    }
}
