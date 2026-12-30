package com.example.ui.voice

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.voice.OfflineRecognitionStatus
import com.example.voice.OfflineVoiceAvailability
import com.example.voice.PhraseValidationResult
import com.example.voice.VoiceCommandCustomizerConfig
import com.example.voice.VoiceCommandCustomizerValidator
import com.example.voice.VoiceCommandDefinition
import com.example.voice.VoiceCommandTestResult
import com.example.voice.WakeWordUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceEngineStatusBanner(
    wakeWordEnabled: Boolean,
    wakeWordState: WakeWordUiState,
    availability: OfflineVoiceAvailability,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val voskReady = wakeWordState.modelInfo.isInstalled
    val androidReady = availability.status == OfflineRecognitionStatus.READY_ON_DEVICE ||
        availability.status == OfflineRecognitionStatus.READY_OFFLINE_PREFERRED

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.panelTop,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .testTag("voice_customizer_status_banner")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusPill(
                    label = stringResource(
                        if (wakeWordEnabled) {
                            R.string.voice_customizer_wake_preserved_on
                        } else {
                            R.string.voice_customizer_wake_preserved_off
                        }
                    ),
                    accent = if (wakeWordEnabled) palette.statusGreen else palette.textSecondary,
                    testTag = "voice_customizer_wake_badge"
                )
                StatusPill(
                    label = stringResource(
                        if (voskReady) {
                            R.string.voice_customizer_vosk_ready
                        } else {
                            R.string.voice_customizer_vosk_missing
                        }
                    ),
                    accent = if (voskReady) palette.statusGreen else palette.warningAmber,
                    testTag = "voice_customizer_vosk_badge"
                )
                if (!voskReady && androidReady) {
                    StatusPill(
                        label = "Android On-Device: Ready",
                        accent = palette.accent,
                        testTag = "voice_customizer_android_badge"
                    )
                }
            }
            Text(
                text = stringResource(R.string.voice_customizer_engine_note),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
    }
}

@Composable
private fun StatusPill(
    label: String,
    accent: androidx.compose.ui.graphics.Color,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier.testTag(testTag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceCommandCard(
    definition: VoiceCommandDefinition,
    enabled: Boolean,
    customPhrases: List<String>,
    onToggleEnabled: (Boolean) -> Unit,
    onAddPhraseClick: () -> Unit,
    onRemoveCustomPhrase: (String) -> Unit,
    onResetCommand: () -> Unit,
    onTryPhrase: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val hasChanges = !enabled || customPhrases.isNotEmpty()

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (enabled) palette.panelTop else palette.panelMid.copy(alpha = 0.72f),
        border = BorderStroke(
            1.dp,
            if (enabled) palette.borderSubtle else palette.warningAmber.copy(alpha = 0.4f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("voice_cmd_card_${definition.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = definition.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (enabled) palette.textPrimary else palette.textSecondary
                        )
                        if (definition.requiresSafetyConfirmation) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = palette.warningAmber.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, palette.warningAmber.copy(alpha = 0.5f))
                            ) {
                                Text(
                                    text = stringResource(R.string.voice_customizer_safety_badge),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = palette.warningAmber,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (!enabled) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = palette.errorCoral.copy(alpha = 0.15f),
                                border = BorderStroke(1.dp, palette.errorCoral.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = stringResource(R.string.voice_customizer_disabled_badge),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = palette.errorCoral,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = definition.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }

                Switch(
                    checked = enabled,
                    onCheckedChange = { checked ->
                        playUiClick()
                        onToggleEnabled(checked)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = palette.onAccent,
                        checkedTrackColor = palette.accent,
                        uncheckedThumbColor = palette.textSecondary,
                        uncheckedTrackColor = palette.panelElevated,
                        uncheckedBorderColor = palette.borderSubtle
                    ),
                    modifier = Modifier.testTag("voice_cmd_toggle_${definition.id}")
                )
            }

            // Custom phrases
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.voice_customizer_custom_label),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.accentSoft
                )
                if (customPhrases.isEmpty()) {
                    Text(
                        text = stringResource(R.string.voice_customizer_empty_custom),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        customPhrases.forEach { phrase ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = palette.accentContainer.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f))
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(start = 10.dp, end = 2.dp)
                                ) {
                                    Text(
                                        text = "\"$phrase\"",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                        color = palette.textPrimary
                                    )
                                    IconButton(
                                        onClick = {
                                            playUiClick()
                                            onRemoveCustomPhrase(phrase)
                                        },
                                        modifier = Modifier.testTag("voice_cmd_remove_${definition.id}_$phrase")
                                    ) {
                                        Icon(
                                            imageVector = AutoDeckKiaNavGlyphs.close(),
                                            contentDescription = "Remove custom phrase $phrase",
                                            tint = palette.textSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Default phrases (compact preview)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.voice_customizer_default_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
                val previewText = definition.defaultPhrases.take(4).joinToString(" • ") { "\"$it\"" } +
                    if (definition.defaultPhrases.size > 4) " (+${definition.defaultPhrases.size - 4} more)" else ""
                Text(
                    text = previewText,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }

            HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.45f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onAddPhraseClick()
                    },
                    enabled = customPhrases.size < VoiceCommandCustomizerConfig.MAX_CUSTOM_PHRASES_PER_COMMAND,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("voice_cmd_add_phrase_${definition.id}")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.add(),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.voice_customizer_add_phrase), maxLines = 1)
                }

                OutlinedButton(
                    onClick = {
                        playUiClick()
                        val example = customPhrases.firstOrNull()
                            ?: definition.examplePhrases.firstOrNull()
                            ?: definition.defaultPhrases.first()
                        onTryPhrase(example)
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("voice_cmd_try_${definition.id}")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.mic(),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.voice_customizer_try_phrase), maxLines = 1)
                }

                Spacer(modifier = Modifier.weight(1f))

                if (hasChanges) {
                    TextButton(
                        onClick = {
                            playUiClick()
                            onResetCommand()
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = palette.textSecondary),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("voice_cmd_reset_${definition.id}")
                    ) {
                        Text(stringResource(R.string.voice_customizer_reset_command))
                    }
                }
            }
        }
    }
}

@Composable
fun VoiceAddPhraseDialog(
    definition: VoiceCommandDefinition,
    config: VoiceCommandCustomizerConfig,
    onDismiss: () -> Unit,
    onSavePhrase: (String) -> PhraseValidationResult
) {
    val palette = LocalAutoDeckTheme.current
    var input by remember { mutableStateOf("") }
    var submittedError by remember { mutableStateOf<String?>(null) }

    val liveValidation = remember(input, config, definition.id) {
        if (input.isBlank()) null
        else VoiceCommandCustomizerValidator.validateNewPhrase(definition.id, input, config)
    }
    val errorText = submittedError ?: (liveValidation as? PhraseValidationResult.Invalid)?.reason

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelTop,
        title = {
            Text(
                text = stringResource(R.string.voice_customizer_add_dialog_title, definition.title),
                color = palette.textPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = input,
                    onValueChange = {
                        input = it
                        submittedError = null
                    },
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.voice_customizer_add_dialog_hint)) },
                    isError = errorText != null,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.borderSubtle,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary,
                        cursorColor = palette.accent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("voice_add_phrase_input")
                )
                if (errorText != null) {
                    Text(
                        text = errorText,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.errorCoral,
                        modifier = Modifier.testTag("voice_add_phrase_error")
                    )
                } else {
                    Text(
                        text = stringResource(R.string.voice_customizer_add_dialog_tip),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val result = onSavePhrase(input)
                    if (result is PhraseValidationResult.Valid) {
                        onDismiss()
                    } else if (result is PhraseValidationResult.Invalid) {
                        submittedError = result.reason
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("voice_add_phrase_save_button")
            ) {
                Text(stringResource(R.string.voice_customizer_save_phrase))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = palette.textSecondary),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(stringResource(R.string.theme_action_cancel))
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceCommandTestPanel(
    testInput: String,
    testResult: VoiceCommandTestResult,
    exampleChips: List<String>,
    wakeWordState: WakeWordUiState,
    availability: OfflineVoiceAvailability,
    onTestInputChange: (String) -> Unit,
    onRunDryRunTest: (String) -> Unit,
    onStartLiveMicTest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val canRunLiveTest = (wakeWordState.modelInfo.isInstalled && availability.hasMicPermission) ||
        availability.canListenOffline

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("voice_customizer_test_panel"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Live Mic Test Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = palette.panelTop,
            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.voice_customizer_test_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
                Text(
                    text = stringResource(R.string.voice_customizer_test_mic_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                Button(
                    onClick = {
                        playUiClick()
                        onStartLiveMicTest()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("voice_customizer_live_test_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.mic(),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.voice_customizer_test_mic_cta),
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (!canRunLiveTest) {
                    Text(
                        text = "Tip: If no Vosk model or offline speech pack is ready, tapping above will explain what is missing instead of faking a result.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.warningAmber
                    )
                }
            }
        }

        // Instant Dry-Run Phrase Checker
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = palette.panelTop,
            border = BorderStroke(1.dp, palette.borderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.voice_customizer_test_dry_run_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = testInput,
                        onValueChange = onTestInputChange,
                        singleLine = true,
                        placeholder = { Text(stringResource(R.string.voice_customizer_test_dry_run_hint)) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.accent,
                            unfocusedBorderColor = palette.borderSubtle,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary,
                            cursorColor = palette.accent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("voice_customizer_dry_run_input")
                    )
                    Button(
                        onClick = {
                            playUiClick()
                            onRunDryRunTest(testInput)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("voice_customizer_dry_run_button")
                    ) {
                        Text(stringResource(R.string.voice_customizer_test_check_cta))
                    }
                }

                // Evaluation result card
                when (testResult) {
                    VoiceCommandTestResult.Empty -> Unit
                    is VoiceCommandTestResult.Matched -> {
                        val accent = if (testResult.requiresSafetyConfirmation) palette.warningAmber else palette.statusGreen
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = accent.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("voice_customizer_test_result_matched")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Matched: ${testResult.command.canonicalLabel}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = accent
                                )
                                Text(
                                    text = buildString {
                                        append(
                                            if (testResult.matchedViaCustomPhrase) "Matched your custom phrase."
                                            else "Matched built-in AutoDeck grammar."
                                        )
                                        if (testResult.requiresSafetyConfirmation) {
                                            append(" Always requires parked-safety confirmation.")
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textPrimary
                                )
                            }
                        }
                    }
                    is VoiceCommandTestResult.Disabled -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.warningAmber.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, palette.warningAmber.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("voice_customizer_test_result_disabled")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Disabled: ${testResult.command.canonicalLabel}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.warningAmber
                                )
                                Text(
                                    text = "This phrase is recognized, but the command is turned off so AutoDeck will not execute it.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textPrimary
                                )
                            }
                        }
                    }
                    is VoiceCommandTestResult.Unrecognized -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = palette.errorCoral.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, palette.errorCoral.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("voice_customizer_test_result_unrecognized")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Not recognized",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.errorCoral
                                )
                                Text(
                                    text = "\"${testResult.input}\" does not match any supported AutoDeck command or custom phrase.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textPrimary
                                )
                            }
                        }
                    }
                }

                // Tappable example chips
                Text(
                    text = stringResource(R.string.voice_customizer_examples_title),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    exampleChips.forEach { example ->
                        OutlinedButton(
                            onClick = {
                                playUiClick()
                                onTestInputChange(example)
                                onRunDryRunTest(example)
                            },
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("voice_example_chip_$example")
                        ) {
                            Text(text = "\"$example\"", maxLines = 1)
                        }
                    }
                }
            }
        }

        // Honest limits & dynamic app info
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = palette.panelElevated.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, palette.borderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.info(),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.voice_customizer_limits_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                }
                Text(
                    text = stringResource(R.string.voice_customizer_limits_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                Text(
                    text = stringResource(R.string.voice_customizer_dynamic_apps_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }
    }
}
