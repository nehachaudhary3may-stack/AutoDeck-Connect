package com.example.ui.voice

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.voice.TtsAvailabilityStatus
import com.example.voice.TtsEngineSnapshot
import com.example.voice.VoiceFeedbackStudioConfig
import com.example.voice.VoiceFeedbackTemplates
import kotlin.math.abs

@Composable
internal fun TtsEngineStatusCard(
    snapshot: TtsEngineSnapshot,
    onOpenSystemTtsSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val statusColor = when (snapshot.status) {
        TtsAvailabilityStatus.READY -> palette.accent
        TtsAvailabilityStatus.NO_OFFLINE_VOICES -> MaterialTheme.colorScheme.tertiary
        TtsAvailabilityStatus.UNAVAILABLE -> MaterialTheme.colorScheme.error
        TtsAvailabilityStatus.CHECKING -> palette.textSecondary
    }
    val statusBadge = when (snapshot.status) {
        TtsAvailabilityStatus.READY -> stringResource(R.string.voice_studio_status_ready)
        TtsAvailabilityStatus.NO_OFFLINE_VOICES -> stringResource(R.string.voice_studio_status_no_offline)
        TtsAvailabilityStatus.UNAVAILABLE -> stringResource(R.string.voice_studio_status_unavailable)
        TtsAvailabilityStatus.CHECKING -> stringResource(R.string.voice_studio_status_checking)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.panelMid,
        border = BorderStroke(
            width = 1.dp,
            color = if (snapshot.status == TtsAvailabilityStatus.UNAVAILABLE) {
                MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
            } else {
                palette.borderSubtle
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("voice_studio_status_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (snapshot.status == TtsAvailabilityStatus.UNAVAILABLE) {
                            AutoDeckKiaNavGlyphs.warning(filled = true)
                        } else {
                            AutoDeckKiaVehicleMediaGlyphs.volume(muted = false)
                        },
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = snapshot.engineLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = snapshot.statusDetail,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = statusBadge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (!snapshot.lastFallbackMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.panelElevated.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("voice_studio_fallback_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.info(filled = true),
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = snapshot.lastFallbackMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textPrimary
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = onOpenSystemTtsSettings,
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("voice_studio_open_tts_settings_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.settings(filled = false),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.voice_studio_open_tts_settings))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SpeechControlsCard(
    config: VoiceFeedbackStudioConfig,
    speechEnabled: Boolean,
    welcomeAnnouncementEnabled: Boolean,
    volumePercent: Int,
    mediaStreamVolume: Int,
    mediaStreamMaxVolume: Int,
    onSpeechEnabledChange: (Boolean) -> Unit,
    onWelcomeEnabledChange: (Boolean) -> Unit,
    onVolumePercentChange: (Int) -> Unit,
    onConfigChange: (VoiceFeedbackStudioConfig) -> Unit,
    onPreviewSample: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.voice_studio_controls_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary
            )

            StudioToggleRow(
                title = stringResource(R.string.voice_studio_master_toggle_title),
                subtitle = stringResource(R.string.voice_studio_master_toggle_desc),
                checked = speechEnabled,
                onCheckedChange = onSpeechEnabledChange,
                testTag = "voice_studio_master_toggle"
            )

            StudioToggleRow(
                title = stringResource(R.string.voice_studio_greeting_toggle_title),
                subtitle = stringResource(R.string.voice_studio_greeting_toggle_desc),
                checked = welcomeAnnouncementEnabled,
                enabled = speechEnabled,
                onCheckedChange = onWelcomeEnabledChange,
                testTag = "voice_studio_greeting_toggle"
            )

            StudioToggleRow(
                title = stringResource(R.string.voice_studio_confirmations_toggle_title),
                subtitle = stringResource(R.string.voice_studio_confirmations_toggle_desc),
                checked = config.commandConfirmationsEnabled,
                enabled = speechEnabled,
                onCheckedChange = { onConfigChange(config.copy(commandConfirmationsEnabled = it)) },
                testTag = "voice_studio_confirmations_toggle"
            )

            StudioToggleRow(
                title = stringResource(R.string.voice_studio_notifications_toggle_title),
                subtitle = stringResource(R.string.voice_studio_notifications_toggle_desc),
                checked = config.notificationAnnouncementsEnabled,
                enabled = speechEnabled,
                onCheckedChange = { onConfigChange(config.copy(notificationAnnouncementsEnabled = it)) },
                testTag = "voice_studio_notifications_toggle"
            )

            StudioToggleRow(
                title = stringResource(R.string.voice_studio_offline_only_title),
                subtitle = stringResource(R.string.voice_studio_offline_only_desc),
                checked = config.offlineOnly,
                onCheckedChange = { onConfigChange(config.copy(offlineOnly = it)) },
                testTag = "voice_studio_offline_only_toggle"
            )

            // Speed Control
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.voice_studio_speed_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = VoiceFeedbackTemplates.formatSpeedLabel(config.normalizedSpeechRate),
                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = palette.accent,
                        modifier = Modifier.testTag("voice_studio_speed_value")
                    )
                }

                Slider(
                    value = config.normalizedSpeechRate,
                    onValueChange = { rate ->
                        val snapped = (rate * 20f).toInt() / 20f
                        onConfigChange(config.copy(speechRate = snapped))
                    },
                    valueRange = VoiceFeedbackStudioConfig.MIN_SPEECH_RATE..VoiceFeedbackStudioConfig.MAX_SPEECH_RATE,
                    enabled = speechEnabled,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.accent,
                        activeTrackColor = palette.accent,
                        inactiveTrackColor = palette.sliderTrackBg
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("voice_studio_speed_slider")
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VoiceFeedbackStudioConfig.SPEED_PRESETS.forEach { (label, rate) ->
                        val selected = abs(config.normalizedSpeechRate - rate) < 0.04f
                        FilterChip(
                            selected = selected,
                            onClick = { onConfigChange(config.copy(speechRate = rate)) },
                            enabled = speechEnabled,
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accentContainer,
                                selectedLabelColor = palette.textPrimary
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("voice_studio_speed_preset_${label.lowercase()}")
                        )
                    }
                }
            }

            // Volume Control
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.voice_studio_volume_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = if (speechEnabled) "${volumePercent.coerceIn(0, 100)}%" else stringResource(R.string.settings_status_off),
                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = if (speechEnabled) palette.accent else palette.textSecondary,
                        modifier = Modifier.testTag("voice_studio_volume_value")
                    )
                }

                Slider(
                    value = volumePercent.coerceIn(0, 100).toFloat(),
                    onValueChange = { onVolumePercentChange(it.toInt().coerceIn(0, 100)) },
                    onValueChangeFinished = onPreviewSample,
                    valueRange = 0f..100f,
                    enabled = speechEnabled,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.accent,
                        activeTrackColor = palette.accent,
                        inactiveTrackColor = palette.sliderTrackBg
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("voice_studio_volume_slider")
                )

                Text(
                    text = stringResource(
                        R.string.voice_studio_media_volume_note,
                        mediaStreamVolume,
                        mediaStreamMaxVolume
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }
    }
}

@Composable
private fun StudioToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = if (enabled) palette.textPrimary else palette.textSecondary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = palette.accent
            ),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag(testTag)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CustomMessagesCard(
    config: VoiceFeedbackStudioConfig,
    driverName: String,
    hideSensitiveNotifications: Boolean,
    onConfigChange: (VoiceFeedbackStudioConfig) -> Unit,
    onPreviewText: (String) -> Unit,
    onResetMessages: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val resolvedGreeting = VoiceFeedbackTemplates.resolveGreeting(config.greetingTemplate, driverName)
    val resolvedConfirmation = VoiceFeedbackTemplates.resolveConfirmation(
        config.confirmationTemplate,
        "Opening Maps"
    )
    val resolvedNotification = VoiceFeedbackTemplates.resolveNotification(
        template = config.notificationTemplate,
        appName = "Messages",
        title = "On my way home",
        hideSensitive = hideSensitiveNotifications
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.voice_studio_messages_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary
                )
                OutlinedButton(
                    onClick = onResetMessages,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("voice_studio_reset_messages_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.restore(),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.voice_studio_reset))
                }
            }

            // Greeting Template
            MessageTemplateEditor(
                label = stringResource(R.string.voice_studio_greeting_label),
                helper = stringResource(R.string.voice_studio_greeting_helper),
                value = config.greetingTemplate,
                previewText = resolvedGreeting,
                inputTestTag = "voice_studio_greeting_input",
                previewButtonTag = "voice_studio_preview_greeting_button",
                onValueChange = { onConfigChange(config.copy(greetingTemplate = it.take(220))) },
                onPreviewClick = { onPreviewText(resolvedGreeting) }
            )

            // Confirmation Template + Presets
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MessageTemplateEditor(
                    label = stringResource(R.string.voice_studio_confirmation_label),
                    helper = stringResource(R.string.voice_studio_confirmation_helper),
                    value = config.confirmationTemplate,
                    previewText = resolvedConfirmation,
                    inputTestTag = "voice_studio_confirmation_input",
                    previewButtonTag = "voice_studio_preview_confirmation_button",
                    onValueChange = { onConfigChange(config.copy(confirmationTemplate = it.take(120))) },
                    onPreviewClick = { onPreviewText(resolvedConfirmation) }
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VoiceFeedbackStudioConfig.CONFIRMATION_PRESETS.forEach { (label, template) ->
                        val selected = config.confirmationTemplate.trim() == template
                        FilterChip(
                            selected = selected,
                            onClick = { onConfigChange(config.copy(confirmationTemplate = template)) },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accentContainer,
                                selectedLabelColor = palette.textPrimary
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("voice_studio_confirm_preset_${label.lowercase()}")
                        )
                    }
                }
            }

            // Notification Announcement Template
            MessageTemplateEditor(
                label = stringResource(R.string.voice_studio_notification_label),
                helper = if (hideSensitiveNotifications) {
                    stringResource(R.string.voice_studio_notification_privacy_note)
                } else {
                    stringResource(R.string.voice_studio_notification_helper)
                },
                value = config.notificationTemplate,
                previewText = resolvedNotification,
                inputTestTag = "voice_studio_notification_input",
                previewButtonTag = "voice_studio_preview_notification_button",
                onValueChange = { onConfigChange(config.copy(notificationTemplate = it.take(180))) },
                onPreviewClick = { onPreviewText(resolvedNotification) }
            )
        }
    }
}

@Composable
private fun MessageTemplateEditor(
    label: String,
    helper: String,
    value: String,
    previewText: String,
    inputTestTag: String,
    previewButtonTag: String,
    onValueChange: (String) -> Unit,
    onPreviewClick: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            supportingText = { Text(helper, color = palette.textSecondary) },
            maxLines = 2,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = palette.accent,
                unfocusedBorderColor = palette.borderSubtle,
                focusedTextColor = palette.textPrimary,
                unfocusedTextColor = palette.textPrimary,
                focusedLabelColor = palette.accent,
                unfocusedLabelColor = palette.textSecondary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(inputTestTag)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Preview: \"$previewText\"",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = onPreviewClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(previewButtonTag)
            ) {
                Icon(
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.volume(muted = false),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.voice_studio_preview))
            }
        }
    }
}
