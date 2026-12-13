package com.example.ui.voice

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.system.LocalUiSoundFeedback
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.voice.VoiceSessionState

/**
 * Minimal automotive-style offline voice listening & feedback popup matching AutoDeck's
 * dark-purple Hyundai-inspired palette.
 */
@Composable
fun VoiceCommandOverlay(
    sessionState: VoiceSessionState,
    onCancel: () -> Unit,
    onConfirmPending: () -> Unit,
    onRetry: (isTestMode: Boolean) -> Unit,
    onOpenVoiceSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visible = sessionState !is VoiceSessionState.Idle
    val playUiClick = LocalUiSoundFeedback.current
    val palette = LocalAutoDeckTheme.current

    if (visible) {
        BackHandler(onBack = onCancel)
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(170)) + scaleIn(initialScale = 0.94f, animationSpec = tween(190)),
        exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.96f, animationSpec = tween(150)),
        modifier = modifier.fillMaxSize()
    ) {
        val scrimInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.62f))
                .clickable(
                    interactionSource = scrimInteraction,
                    indication = null,
                    onClick = onCancel
                )
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp)
                .testTag("voice_command_overlay"),
            contentAlignment = Alignment.Center
        ) {
            val cardInteraction = remember { MutableInteractionSource() }
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = palette.panelTop,
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.48f)),
                shadowElevation = 16.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .clickable(
                        interactionSource = cardInteraction,
                        indication = null,
                        onClick = {}
                    )
                    .testTag("voice_popup_card")
            ) {
                Column(
                    modifier = Modifier
                        .background(Brush.verticalGradient(listOf(palette.panelTop, palette.panelBottom)))
                        .padding(horizontal = 28.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Subtle Offline Badge Header
                    val isTestMode = when (sessionState) {
                        is VoiceSessionState.Listening -> sessionState.isTestMode
                        is VoiceSessionState.Processing -> sessionState.isTestMode
                        is VoiceSessionState.Success -> sessionState.isTestMode
                        is VoiceSessionState.Failure -> sessionState.isTestMode
                        else -> false
                    }
                    val isWakeTriggered =
                        (sessionState as? VoiceSessionState.Listening)?.isWakeWordTriggered == true
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VoiceBadgePill(
                            text = stringResource(R.string.voice_offline_badge),
                            accentColor = palette.accent
                        )
                        if (isWakeTriggered) {
                            VoiceBadgePill(
                                text = stringResource(R.string.voice_creta_badge),
                                accentColor = palette.statusGreen
                            )
                        }
                        if (isTestMode) {
                            VoiceBadgePill(
                                text = stringResource(R.string.voice_test_mode_badge),
                                accentColor = palette.statusGreen
                            )
                        }
                    }

                    when (sessionState) {
                        is VoiceSessionState.Listening -> {
                            ListeningPulseBadge(rmsDb = sessionState.rmsDb)

                            Text(
                                text = stringResource(
                                    if (sessionState.isWakeWordTriggered) {
                                        R.string.voice_listening_creta_title
                                    } else {
                                        R.string.voice_listening_title
                                    }
                                ),
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 22.sp
                                ),
                                color = palette.textPrimary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("voice_listening_label")
                            )

                            val subtitleText = sessionState.partialTranscript.ifBlank {
                                stringResource(R.string.voice_prompt_hint)
                            }
                            Text(
                                text = if (sessionState.partialTranscript.isNotBlank()) {
                                    "\"${sessionState.partialTranscript}\""
                                } else {
                                    subtitleText
                                },
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = if (sessionState.partialTranscript.isNotBlank()) 18.sp else 14.sp
                                ),
                                color = if (sessionState.partialTranscript.isNotBlank()) palette.accentSoft else palette.textSecondary,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("voice_recognized_text")
                            )

                            OutlinedButton(
                                onClick = {
                                    playUiClick()
                                    onCancel()
                                },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, palette.borderSubtle),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("voice_cancel_button")
                            ) {
                                Text(text = stringResource(R.string.voice_cancel))
                            }
                        }

                        is VoiceSessionState.Processing -> {
                            Box(
                                modifier = Modifier
                                    .size(74.dp)
                                    .clip(CircleShape)
                                    .background(palette.panelElevated)
                                    .border(1.2.dp, palette.accent.copy(alpha = 0.55f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    color = palette.accent,
                                    strokeWidth = 3.dp,
                                    modifier = Modifier.size(34.dp)
                                )
                            }

                            Text(
                                text = stringResource(R.string.voice_processing_title),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary,
                                textAlign = TextAlign.Center
                            )

                            if (sessionState.transcript.isNotBlank()) {
                                Text(
                                    text = "\"${sessionState.transcript}\"",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = palette.accentSoft,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        is VoiceSessionState.NeedsConfirmation -> {
                            val accent = if (sessionState.isSafetyWarning) palette.warningAmber else palette.accent
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = 0.16f))
                                    .border(1.4.dp, accent.copy(alpha = 0.65f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (sessionState.isSafetyWarning) {
                                        Icons.Rounded.VerifiedUser
                                    } else {
                                        Icons.Rounded.Mic
                                    },
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(34.dp)
                                )
                            }

                            Text(
                                text = sessionState.title,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary,
                                textAlign = TextAlign.Center
                            )

                            if (sessionState.recognizedTranscript.isNotBlank()) {
                                Text(
                                    text = "\"${sessionState.recognizedTranscript}\"",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.accentSoft,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.testTag("voice_recognized_text")
                                )
                            }

                            Text(
                                text = sessionState.message,
                                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                                color = palette.textPrimary.copy(alpha = 0.90f),
                                textAlign = TextAlign.Center
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        playUiClick()
                                        onCancel()
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, palette.borderSubtle),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 12.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("voice_confirm_cancel_button")
                                ) {
                                    Text(text = stringResource(R.string.voice_cancel))
                                }

                                Button(
                                    onClick = {
                                        playUiClick()
                                        onConfirmPending()
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.accent,
                                        contentColor = palette.onAccent
                                    ),
                                    contentPadding = PaddingValues(horizontal = 26.dp, vertical = 12.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("voice_confirm_accept_button")
                                ) {
                                    Text(
                                        text = stringResource(R.string.voice_confirm),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        is VoiceSessionState.Success -> {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(palette.statusGreen.copy(alpha = 0.16f))
                                    .border(1.4.dp, palette.statusGreen.copy(alpha = 0.65f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = palette.statusGreen,
                                    modifier = Modifier.size(36.dp)
                                )
                            }

                            if (sessionState.recognizedTranscript.isNotBlank()) {
                                Text(
                                    text = "\"${sessionState.recognizedTranscript}\"",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.accentSoft,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("voice_recognized_text")
                                )
                            }

                            Text(
                                text = sessionState.confirmationMessage,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 20.sp
                                ),
                                color = palette.textPrimary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("voice_confirmation_text")
                            )
                        }

                        is VoiceSessionState.Failure -> {
                            val iconTint = if (sessionState.showVoiceSettingsAction) palette.warningAmber else palette.errorCoral
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(iconTint.copy(alpha = 0.16f))
                                    .border(1.4.dp, iconTint.copy(alpha = 0.60f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (sessionState.showVoiceSettingsAction) {
                                        Icons.Rounded.MicOff
                                    } else {
                                        Icons.Rounded.ErrorOutline
                                    },
                                    contentDescription = null,
                                    tint = iconTint,
                                    modifier = Modifier.size(34.dp)
                                )
                            }

                            Text(
                                text = sessionState.title,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("voice_error_title")
                            )

                            if (!sessionState.recognizedTranscript.isNullOrBlank()) {
                                Text(
                                    text = "\"${sessionState.recognizedTranscript}\"",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.accentSoft,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("voice_recognized_text")
                                )
                            }

                            Text(
                                text = sessionState.detailMessage,
                                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                                color = palette.textSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("voice_error_detail")
                            )

                            Spacer(modifier = Modifier.height(2.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        playUiClick()
                                        onCancel()
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, palette.borderSubtle),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("voice_dismiss_button")
                                ) {
                                    Text(text = stringResource(R.string.voice_dismiss))
                                }

                                if (sessionState.showVoiceSettingsAction) {
                                    Button(
                                        onClick = {
                                            playUiClick()
                                            onCancel()
                                            onOpenVoiceSettings()
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = palette.accent,
                                            contentColor = palette.onAccent
                                        ),
                                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("voice_open_settings_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Settings,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.voice_open_voice_settings),
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                } else if (sessionState.showRetryAction) {
                                    Button(
                                        onClick = {
                                            playUiClick()
                                            onRetry(sessionState.isTestMode)
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = palette.accent,
                                            contentColor = palette.onAccent
                                        ),
                                        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 12.dp),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("voice_retry_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Mic,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = stringResource(R.string.voice_try_again),
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }

                        VoiceSessionState.Idle -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun ListeningPulseBadge(rmsDb: Float) {
    val palette = LocalAutoDeckTheme.current
    val infiniteTransition = rememberInfiniteTransition(label = "voice_pulse_transition")
    val pulsePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "voice_pulse_phase"
    )
    val normalizedLevel = ((rmsDb + 2f) / 12f).coerceIn(0f, 1f)
    val smoothLevel by animateFloatAsState(
        targetValue = normalizedLevel,
        animationSpec = tween(durationMillis = 120),
        label = "voice_rms_smooth"
    )

    Box(
        modifier = Modifier.size(118.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val maxRadius = size.minDimension / 2f
            val baseRadius = maxRadius * 0.56f

            // Outer expanding subtle ring
            val ring1Radius = baseRadius + (maxRadius - baseRadius) * pulsePhase
            val ring1Alpha = (1f - pulsePhase) * 0.45f
            drawCircle(
                color = palette.accent.copy(alpha = ring1Alpha),
                radius = ring1Radius,
                style = Stroke(width = 2.5.dp.toPx())
            )

            // Secondary phase-offset ring
            val phase2 = (pulsePhase + 0.5f) % 1f
            val ring2Radius = baseRadius + (maxRadius - baseRadius) * phase2
            val ring2Alpha = (1f - phase2) * 0.35f
            drawCircle(
                color = palette.accentSoft.copy(alpha = ring2Alpha),
                radius = ring2Radius,
                style = Stroke(width = 2.dp.toPx())
            )

            // Live audio amplitude halo
            val reactiveRadius = baseRadius + (maxRadius * 0.24f * smoothLevel)
            drawCircle(
                color = palette.accent.copy(alpha = 0.16f + (0.18f * smoothLevel)),
                radius = reactiveRadius
            )
        }

        Box(
            modifier = Modifier
                .size(66.dp)
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(palette.accentContainer, palette.panelElevated)
                    )
                )
                .border(BorderStroke(1.8.dp, palette.accent), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Mic,
                contentDescription = stringResource(R.string.cd_voice_mic_button),
                tint = palette.iconPrimary,
                modifier = Modifier.size(32.dp)
            )
        }
    }
}

@Composable
private fun VoiceBadgePill(
    text: String,
    accentColor: Color
) {
    Surface(
        color = accentColor.copy(alpha = 0.15f),
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.4.sp
            ),
            color = accentColor,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
        )
    }
}
