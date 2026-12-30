package com.example.ui.settings

import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import com.example.data.LauncherPreferences
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemPanelCard
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.voice.OfflineRecognitionStatus
import com.example.voice.OfflineVoiceAvailability
import com.example.voice.VoiceLanguageRegistry
import com.example.voice.WakeWordEngineStatus
import com.example.voice.WakeWordUiState
import kotlin.math.roundToInt

/**
 * Unified Voice Assistant settings section inside AutoDeck Settings.
 * Houses offline "Creta" wake-word controls, Vosk model import/status,
 * recognition engine & microphone permission status, Voice Response volume,
 * and live diagnostic tests (Test Microphone, Test Wake Word, Test Voice Command).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OfflineVoiceSettingsSection(
    preferences: LauncherPreferences,
    availability: OfflineVoiceAvailability,
    wakeWordState: WakeWordUiState,
    onWakeWordEnabledChange: (Boolean) -> Unit,
    onImportVoskModelSelected: (Uri) -> Unit,
    onRemoveVoskModelClick: () -> Unit,
    onToggleMicTestClick: () -> Unit,
    onToggleWakeWordTestClick: () -> Unit,
    onVoiceResponseEnabledChange: (Boolean) -> Unit,
    onVoiceResponseVolumeChange: (Int) -> Unit,
    onVoiceResponseVolumePreview: () -> Unit,
    onVoiceCommandsEnabledChange: (Boolean) -> Unit,
    onVoiceLanguageSelected: (String) -> Unit,
    onRequestMicPermissionClick: () -> Unit,
    onRequestNotificationPermissionClick: () -> Unit,
    onOpenAppSettingsClick: () -> Unit,
    onRefreshAvailabilityClick: () -> Unit,
    onOpenVoiceInputSettingsClick: () -> Unit,
    onTestVoiceRecognitionClick: () -> Unit,
    activeTtsVoiceLabel: String = "",
    onMaleVoicePreferredChange: (Boolean) -> Unit = {},
    onOpenVoiceCustomizerClick: (() -> Unit)? = null,
    onOpenVoiceFeedbackStudioClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val playUiClick = LocalUiSoundFeedback.current
    val palette = LocalAutoDeckTheme.current
    val wakeEnabled = preferences.wakeWordEnabled
    val pushToTalkEnabled = preferences.voiceCommandsEnabled
    val responseEnabled = preferences.voiceResponseEnabled

    val openVoskZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportVoskModelSelected(uri)
        }
    }

    OemPanelCard(
        cornerRadius = 16.dp,
        modifier = modifier.testTag("settings_offline_voice_section")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Section Header + Active Wake Word Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (wakeEnabled || pushToTalkEnabled) AutoDeckKiaVehicleMediaGlyphs.mic() else AutoDeckKiaVehicleMediaGlyphs.micOff(),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = stringResource(R.string.settings_section_voice),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                }

                Surface(
                    color = palette.accentContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f))
                ) {
                    Text(
                        text = stringResource(R.string.settings_voice_wake_word_label),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        modifier = Modifier
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("settings_wake_word_badge")
                    )
                }
            }

            // 1. Wake Word ("Creta") ON/OFF Toggle
            VoiceSwitchCardRow(
                title = stringResource(R.string.settings_voice_wake_word_title),
                subtitle = stringResource(R.string.settings_voice_wake_word_desc),
                checked = wakeEnabled,
                onCheckedChange = { checked ->
                    playUiClick()
                    onWakeWordEnabledChange(checked)
                },
                statusTestTag = "settings_wake_word_status",
                switchTestTag = "settings_wake_word_toggle"
            )

            // 2. Imported Offline Vosk Voice Model Card
            VoskModelCard(
                wakeWordState = wakeWordState,
                onImportClick = {
                    playUiClick()
                    openVoskZipLauncher.launch(
                        arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")
                    )
                },
                onRemoveClick = {
                    playUiClick()
                    onRemoveVoskModelClick()
                }
            )

            // 3. Offline Recognition Engine Status Card (Vosk + Android On-Device)
            OfflineEngineStatusCard(
                availability = availability,
                wakeWordState = wakeWordState,
                onRefreshClick = {
                    playUiClick()
                    onRefreshAvailabilityClick()
                },
                onOpenVoiceSettingsClick = {
                    playUiClick()
                    onOpenVoiceInputSettingsClick()
                }
            )

            // 4. Microphone & Foreground Notification Permission Status Card
            MicrophonePermissionCard(
                hasMicPermission = availability.hasMicPermission,
                hasNotificationPermission = wakeWordState.hasNotificationPermission,
                wakeWordEnabled = wakeEnabled,
                onRequestMicClick = {
                    playUiClick()
                    onRequestMicPermissionClick()
                },
                onRequestNotifClick = {
                    playUiClick()
                    onRequestNotificationPermissionClick()
                },
                onOpenAppSettingsClick = {
                    playUiClick()
                    onOpenAppSettingsClick()
                }
            )

            HorizontalDivider(color = palette.borderSubtle)

            // 5. Voice Response ON/OFF & Volume Slider + Male Offline Voice Toggle
            VoiceResponseControls(
                enabled = responseEnabled,
                volumePercent = preferences.voiceResponseVolumePercent,
                preferMaleVoice = preferences.ttsMaleVoicePreferred,
                activeTtsVoiceLabel = activeTtsVoiceLabel,
                onEnabledChange = { checked ->
                    playUiClick()
                    onVoiceResponseEnabledChange(checked)
                },
                onMaleVoicePreferredChange = { checked ->
                    playUiClick()
                    onMaleVoicePreferredChange(checked)
                },
                onVolumeChange = onVoiceResponseVolumeChange,
                onVolumePreview = onVoiceResponseVolumePreview
            )

            HorizontalDivider(color = palette.borderSubtle)

            // 6. Diagnostic Tests: Test Microphone, Test Wake Word, Test Voice Command
            VoiceDiagnosticTestsBlock(
                wakeWordState = wakeWordState,
                onToggleMicTestClick = {
                    playUiClick()
                    onToggleMicTestClick()
                },
                onToggleWakeWordTestClick = {
                    playUiClick()
                    onToggleWakeWordTestClick()
                },
                onTestCommandClick = {
                    playUiClick()
                    onTestVoiceRecognitionClick()
                },
                onOpenVoiceCustomizerClick = onOpenVoiceCustomizerClick?.let { open ->
                    {
                        playUiClick()
                        open()
                    }
                },
                onOpenVoiceFeedbackStudioClick = onOpenVoiceFeedbackStudioClick?.let { open ->
                    {
                        playUiClick()
                        open()
                    }
                }
            )

            HorizontalDivider(color = palette.borderSubtle)

            // 7. Home Screen Push-to-Talk Toggle & Language Selection (no duplicate section)
            VoiceSwitchCardRow(
                title = stringResource(R.string.settings_voice_enabled_title),
                subtitle = stringResource(R.string.settings_voice_enabled_desc),
                checked = pushToTalkEnabled,
                onCheckedChange = { checked ->
                    playUiClick()
                    onVoiceCommandsEnabledChange(checked)
                },
                statusTestTag = "settings_voice_enabled_status",
                switchTestTag = "settings_voice_enabled_toggle"
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.settings_voice_language_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VoiceLanguageRegistry.supportedLanguages.forEach { option ->
                        val selected = VoiceLanguageRegistry.normalizeTag(preferences.voiceLanguageTag) ==
                            VoiceLanguageRegistry.normalizeTag(option.bcp47Tag)
                        FilterChip(
                            selected = selected,
                            onClick = {
                                playUiClick()
                                onVoiceLanguageSelected(option.bcp47Tag)
                            },
                            label = { Text(text = option.shortLabel, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accentContainer,
                                selectedLabelColor = palette.textPrimary,
                                containerColor = palette.panelElevated.copy(alpha = 0.5f),
                                labelColor = palette.textSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = palette.borderSubtle,
                                selectedBorderColor = palette.accent
                            ),
                            modifier = Modifier.testTag("settings_voice_lang_${option.bcp47Tag}")
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.settings_voice_language_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }

            Text(
                text = stringResource(R.string.settings_voice_privacy_note),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
    }
}

@Composable
private fun VoiceSwitchCardRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    statusTestTag: String,
    switchTestTag: String
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.panelElevated.copy(alpha = 0.55f))
            .border(BorderStroke(1.dp, palette.borderSubtle), RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
                Surface(
                    color = if (checked) {
                        palette.statusGreen.copy(alpha = 0.18f)
                    } else {
                        palette.textSecondary.copy(alpha = 0.14f)
                    },
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(
                        1.dp,
                        if (checked) palette.statusGreen.copy(alpha = 0.55f) else palette.borderSubtle
                    )
                ) {
                    Text(
                        text = stringResource(
                            if (checked) R.string.settings_status_on else R.string.settings_status_off
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (checked) palette.statusGreen else palette.textSecondary,
                        modifier = Modifier
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                            .testTag(statusTestTag)
                    )
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = palette.accent,
                uncheckedThumbColor = palette.textSecondary,
                uncheckedTrackColor = palette.panelMid,
                uncheckedBorderColor = palette.borderSubtle
            ),
            modifier = Modifier.testTag(switchTestTag)
        )
    }
}

@Composable
private fun VoskModelCard(
    wakeWordState: WakeWordUiState,
    onImportClick: () -> Unit,
    onRemoveClick: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val modelInfo = wakeWordState.modelInfo
    Surface(
        color = palette.panelElevated.copy(alpha = 0.6f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (modelInfo.isInstalled) AutoDeckKiaNavGlyphs.checkCircle(filled = true) else AutoDeckKiaNavGlyphs.warning(),
                    contentDescription = null,
                    tint = if (modelInfo.isInstalled) palette.statusGreen else palette.warningAmber,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_voice_model_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    val detailLine = if (modelInfo.isInstalled) {
                        val sizePart = modelInfo.sizeMegabytesLabel.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
                        "${modelInfo.displayName}$sizePart"
                    } else {
                        modelInfo.statusDetail
                    }
                    Text(
                        text = detailLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        modifier = Modifier.testTag("settings_vosk_model_status_text")
                    )
                }
            }

            if (wakeWordState.isImportingModel) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(
                            R.string.settings_voice_model_importing,
                            wakeWordState.importProgressPercent
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.accent
                    )
                    LinearProgressIndicator(
                        progress = { (wakeWordState.importProgressPercent / 100f).coerceIn(0f, 1f) },
                        color = palette.accent,
                        trackColor = palette.sliderTrackBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onImportClick,
                    enabled = !wakeWordState.isImportingModel,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("settings_vosk_import_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.upload(),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.settings_voice_model_import),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (modelInfo.isInstalled) {
                    TextButton(
                        onClick = onRemoveClick,
                        enabled = !wakeWordState.isImportingModel,
                        colors = ButtonDefaults.textButtonColors(contentColor = palette.textSecondary),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("settings_vosk_remove_button")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.delete(),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = stringResource(R.string.settings_voice_model_remove), maxLines = 1)
                    }
                }
            }

            if (!modelInfo.isInstalled) {
                Text(
                    text = stringResource(R.string.settings_voice_model_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }
    }
}

@Composable
private fun OfflineEngineStatusCard(
    availability: OfflineVoiceAvailability,
    wakeWordState: WakeWordUiState,
    onRefreshClick: () -> Unit,
    onOpenVoiceSettingsClick: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val voskReady = wakeWordState.modelInfo.isInstalled
    val isActiveGood = voskReady ||
        availability.status == OfflineRecognitionStatus.READY_ON_DEVICE ||
        availability.status == OfflineRecognitionStatus.READY_OFFLINE_PREFERRED

    Surface(
        color = palette.panelElevated.copy(alpha = 0.55f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (wakeWordState.status == WakeWordEngineStatus.LOADING_MODEL ||
                    (!voskReady && availability.status == OfflineRecognitionStatus.CHECKING)
                ) {
                    CircularProgressIndicator(
                        color = palette.accent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Icon(
                        imageVector = if (isActiveGood) AutoDeckKiaNavGlyphs.checkCircle(filled = true) else AutoDeckKiaNavGlyphs.warning(),
                        contentDescription = null,
                        tint = if (isActiveGood) palette.statusGreen else palette.warningAmber,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.settings_voice_offline_status_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Vosk Wake Engine: ${wakeWordState.statusMessage}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (wakeWordState.isActivelyArmed) palette.statusGreen else palette.textPrimary.copy(alpha = 0.88f),
                        modifier = Modifier.testTag("settings_wake_engine_status_text")
                    )
                    Text(
                        text = "Android On-Device: ${
                            availability.statusMessage.ifBlank {
                                stringResource(R.string.settings_voice_offline_checking)
                            }
                        }",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        modifier = Modifier.testTag("settings_voice_offline_status_text")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onRefreshClick,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("settings_voice_recheck_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.refresh(),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.settings_voice_refresh_status), maxLines = 1)
                }

                OutlinedButton(
                    onClick = onOpenVoiceSettingsClick,
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("settings_voice_input_settings_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.settings(),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.settings_voice_download_packs), maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun MicrophonePermissionCard(
    hasMicPermission: Boolean,
    hasNotificationPermission: Boolean,
    wakeWordEnabled: Boolean,
    onRequestMicClick: () -> Unit,
    onRequestNotifClick: () -> Unit,
    onOpenAppSettingsClick: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        color = palette.panelElevated.copy(alpha = 0.55f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (hasMicPermission) AutoDeckKiaNavGlyphs.checkCircle(filled = true) else AutoDeckKiaNavGlyphs.warning(),
                    contentDescription = null,
                    tint = if (hasMicPermission) palette.statusGreen else palette.warningAmber,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_voice_mic_permission_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    Text(
                        text = stringResource(
                            if (hasMicPermission) {
                                R.string.settings_voice_mic_granted
                            } else {
                                R.string.settings_voice_mic_denied
                            }
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        modifier = Modifier.testTag("settings_voice_mic_status_text")
                    )
                }
                OutlinedButton(
                    onClick = {
                        if (hasMicPermission) onOpenAppSettingsClick() else onRequestMicClick()
                    },
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("settings_voice_mic_permission_button")
                ) {
                    Text(
                        text = stringResource(
                            if (hasMicPermission) {
                                R.string.settings_voice_app_settings
                            } else {
                                R.string.settings_voice_grant_permission
                            }
                        ),
                        maxLines = 1
                    )
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                wakeWordEnabled && !hasNotificationPermission
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.settings_voice_notif_permission_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.warningAmber,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onRequestNotifClick,
                        colors = ButtonDefaults.textButtonColors(contentColor = palette.accent),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("settings_voice_notif_permission_button")
                    ) {
                        Text(text = stringResource(R.string.settings_voice_allow_notifications), maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceResponseControls(
    enabled: Boolean,
    volumePercent: Int,
    preferMaleVoice: Boolean,
    activeTtsVoiceLabel: String,
    onEnabledChange: (Boolean) -> Unit,
    onMaleVoicePreferredChange: (Boolean) -> Unit,
    onVolumeChange: (Int) -> Unit,
    onVolumePreview: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    var sliderValue by remember { mutableFloatStateOf(volumePercent.toFloat()) }
    var isDragging by remember { mutableStateOf(false) }

    LaunchedEffect(volumePercent, isDragging) {
        if (!isDragging) {
            sliderValue = volumePercent.toFloat()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        VoiceSwitchCardRow(
            title = stringResource(R.string.settings_voice_response_title),
            subtitle = stringResource(R.string.settings_voice_response_desc),
            checked = enabled,
            onCheckedChange = onEnabledChange,
            statusTestTag = "settings_voice_response_status",
            switchTestTag = "settings_voice_response_toggle"
        )

        VoiceSwitchCardRow(
            title = stringResource(R.string.settings_voice_male_tts_title),
            subtitle = stringResource(R.string.settings_voice_male_tts_desc),
            checked = preferMaleVoice,
            onCheckedChange = onMaleVoicePreferredChange,
            statusTestTag = "settings_voice_male_tts_status",
            switchTestTag = "settings_voice_male_tts_toggle"
        )

        if (activeTtsVoiceLabel.isNotBlank()) {
            Text(
                text = stringResource(R.string.settings_voice_active_tts_label, activeTtsVoiceLabel),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                modifier = Modifier.testTag("settings_voice_active_tts_label")
            )
        }

        Surface(
            color = palette.panelElevated.copy(alpha = if (enabled) 0.6f else 0.35f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, palette.borderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val displayedPercent = sliderValue.roundToInt().coerceIn(0, 100)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.settings_voice_response_volume_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (enabled) palette.textPrimary else palette.textSecondary
                    )
                    Text(
                        text = when {
                            !enabled -> stringResource(R.string.settings_status_off)
                            displayedPercent == 0 -> stringResource(R.string.settings_ui_sound_muted)
                            else -> "$displayedPercent%"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (enabled) palette.accent else palette.textSecondary,
                        modifier = Modifier.testTag("settings_voice_response_volume_value")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (enabled && displayedPercent > 0) {
                            AutoDeckKiaVehicleMediaGlyphs.volume(muted = false)
                        } else {
                            AutoDeckKiaVehicleMediaGlyphs.volume(muted = true)
                        },
                        contentDescription = null,
                        tint = if (enabled) palette.textSecondary else palette.textSecondary.copy(alpha = 0.45f),
                        modifier = Modifier.size(20.dp)
                    )
                    Slider(
                        value = sliderValue,
                        onValueChange = { value ->
                            isDragging = true
                            sliderValue = value
                            onVolumeChange(value.roundToInt().coerceIn(0, 100))
                        },
                        onValueChangeFinished = {
                            isDragging = false
                            onVolumePreview()
                        },
                        valueRange = 0f..100f,
                        enabled = enabled,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.accent,
                            activeTrackColor = palette.accent,
                            inactiveTrackColor = palette.sliderTrackBg,
                            disabledThumbColor = palette.textSecondary.copy(alpha = 0.55f),
                            disabledActiveTrackColor = palette.textSecondary.copy(alpha = 0.30f),
                            disabledInactiveTrackColor = palette.sliderTrackBg.copy(alpha = 0.50f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_voice_response_volume_slider")
                    )
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.volume(muted = false),
                        contentDescription = null,
                        tint = if (enabled) palette.iconPrimary else palette.textSecondary.copy(alpha = 0.45f),
                        modifier = Modifier.size(20.dp)
                    )
                }

                Text(
                    text = stringResource(R.string.settings_voice_response_volume_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }
    }
}

@Composable
private fun VoiceDiagnosticTestsBlock(
    wakeWordState: WakeWordUiState,
    onToggleMicTestClick: () -> Unit,
    onToggleWakeWordTestClick: () -> Unit,
    onTestCommandClick: () -> Unit,
    onOpenVoiceCustomizerClick: (() -> Unit)? = null,
    onOpenVoiceFeedbackStudioClick: (() -> Unit)? = null
) {
    val palette = LocalAutoDeckTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onToggleMicTestClick,
                border = BorderStroke(
                    1.dp,
                    if (wakeWordState.isTestingMic) palette.statusGreen else palette.accent.copy(alpha = 0.7f)
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = if (wakeWordState.isTestingMic) palette.statusGreen else palette.textPrimary
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("settings_voice_test_mic_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.equalizer(),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(
                        if (wakeWordState.isTestingMic) {
                            R.string.settings_voice_stop_mic_test
                        } else {
                            R.string.settings_voice_test_mic_button
                        }
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            OutlinedButton(
                onClick = onToggleWakeWordTestClick,
                border = BorderStroke(
                    1.dp,
                    if (wakeWordState.isTestingWakeWord) palette.statusGreen else palette.accent.copy(alpha = 0.7f)
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = if (wakeWordState.isTestingWakeWord) palette.statusGreen else palette.textPrimary
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("settings_voice_test_wake_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.mic(),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(
                        if (wakeWordState.isTestingWakeWord) {
                            R.string.settings_voice_stop_wake_test
                        } else {
                            R.string.settings_voice_test_wake_button
                        }
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Live Microphone Input Meter (shown while testing mic or wake word)
        if (wakeWordState.isTestingMic || wakeWordState.isTestingWakeWord) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LinearProgressIndicator(
                    progress = { wakeWordState.liveAudioLevel.coerceIn(0f, 1f) },
                    color = palette.statusGreen,
                    trackColor = palette.sliderTrackBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .testTag("settings_voice_mic_level_bar")
                )
            }
        }

        if (wakeWordState.micTestMessage.isNotBlank()) {
            Text(
                text = wakeWordState.micTestMessage,
                style = MaterialTheme.typography.bodySmall,
                color = if (wakeWordState.micTestMessage.contains("detected", ignoreCase = true)) {
                    palette.statusGreen
                } else {
                    palette.textSecondary
                },
                modifier = Modifier.testTag("settings_voice_mic_test_result")
            )
        }

        if (wakeWordState.wakeWordTestResult.isNotBlank()) {
            Text(
                text = wakeWordState.wakeWordTestResult,
                style = MaterialTheme.typography.bodySmall,
                color = if (wakeWordState.wakeWordTestResult.contains("Detected", ignoreCase = true)) {
                    palette.statusGreen
                } else {
                    palette.textSecondary
                },
                modifier = Modifier.testTag("settings_voice_wake_test_result")
            )
        }

        Button(
            onClick = onTestCommandClick,
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.accent,
                contentColor = palette.onAccent
            ),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("settings_voice_test_button")
        ) {
            Icon(
                imageVector = AutoDeckKiaVehicleMediaGlyphs.mic(),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.settings_voice_test_button),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (onOpenVoiceCustomizerClick != null) {
            OutlinedButton(
                onClick = onOpenVoiceCustomizerClick,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("settings_voice_open_customizer_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.edit(),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.voice_customizer_open_cta),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (onOpenVoiceFeedbackStudioClick != null) {
            OutlinedButton(
                onClick = onOpenVoiceFeedbackStudioClick,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("settings_voice_open_studio_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.volume(muted = false),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.voice_studio_open_full_cta),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
