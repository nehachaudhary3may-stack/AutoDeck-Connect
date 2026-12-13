package com.example.ui.connectivity

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.connectivity.ActiveCallState
import com.example.connectivity.CallPhase
import com.example.connectivity.ContactsCallLogRepository
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemPanelCard
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground

/**
 * Premium automotive Incoming & Active Call interface.
 *
 * - Displays large caller name/number, Bluetooth Hands-Free badge, pulsing ring halo for incoming calls,
 *   huge Answer (green) and Decline/End (red) buttons, and real Mic Mute / Speaker / Minimize controls.
 * - When minimized during an active call, displays a sleek top floating return-to-call pill so the
 *   driver can glance at navigation while staying in control.
 */
@Composable
fun IncomingCallOverlay(
    callState: ActiveCallState,
    onAnswer: () -> Unit,
    onDeclineOrEnd: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onMinimize: () -> Unit,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    // Compact minimized banner when driver minimizes an active call
    AnimatedVisibility(
        visible = callState.isInCall && callState.isMinimized && callState.phase != CallPhase.RINGING_INCOMING,
        enter = slideInVertically { -it } + fadeIn(tween(200)),
        exit = slideOutVertically { -it } + fadeOut(tween(180)),
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 24.dp, vertical = 10.dp)
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            Row(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xE6142A1E))
                    .border(1.2.dp, Color(0xFF4CD97B).copy(alpha = 0.65f), RoundedCornerShape(999.dp))
                    .clickable {
                        playUiClick()
                        onExpand()
                    }
                    .padding(horizontal = 18.dp, vertical = 10.dp)
                    .testTag("active_call_minimized_banner"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhoneInTalk,
                    contentDescription = null,
                    tint = Color(0xFF4CD97B),
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = callState.displayCaller,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (callState.phase == CallPhase.ACTIVE) {
                        ContactsCallLogRepository.formatCallDuration(callState.durationSeconds)
                    } else {
                        stringResource(R.string.connectivity_call_dialing)
                    },
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    color = Color(0xFF4CD97B)
                )
                Button(
                    onClick = {
                        playUiClick()
                        onDeclineOrEnd()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD93848), contentColor = Color.White),
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(Icons.Rounded.CallEnd, contentDescription = stringResource(R.string.connectivity_call_end), modifier = Modifier.size(16.dp))
                }
            }
        }
    }

    // Full-screen automotive Incoming / Active Call interface
    AnimatedVisibility(
        visible = callState.isInCall && (!callState.isMinimized || callState.phase == CallPhase.RINGING_INCOMING),
        enter = fadeIn(tween(220)),
        exit = fadeOut(tween(200)),
        modifier = modifier.fillMaxSize()
    ) {
        val isRinging = callState.phase == CallPhase.RINGING_INCOMING
        val pulseTransition = rememberInfiniteTransition(label = "call_pulse")
        val pulseScale by pulseTransition.animateFloat(
            initialValue = 0.92f,
            targetValue = 1.24f,
            animationSpec = infiniteRepeatable(
                animation = tween(1200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "call_halo_scale"
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(palette.backgroundTop, palette.backgroundBottom)
                    )
                )
                .testTag("incoming_call_overlay")
        ) {
            ThemeDecorativeBackground(palette = palette)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                contentAlignment = Alignment.Center
            ) {
                OemPanelCard(
                    modifier = Modifier
                        .widthIn(max = 760.dp)
                        .fillMaxWidth(),
                    cornerRadius = 24.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 28.dp, vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Top status bar: Bluetooth Hands-Free badge + Minimize button (active call only)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(palette.accent.copy(alpha = 0.16f))
                                    .border(1.dp, palette.accent.copy(alpha = 0.40f), RoundedCornerShape(999.dp))
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BluetoothConnected,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (callState.isBluetoothAudioActive) {
                                        stringResource(R.string.connectivity_call_bt_badge)
                                    } else {
                                        stringResource(R.string.panel_phone)
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textPrimary
                                )
                            }

                            if (!isRinging) {
                                OutlinedButton(
                                    onClick = {
                                        playUiClick()
                                        onMinimize()
                                    },
                                    border = BorderStroke(1.dp, palette.borderSubtle),
                                    shape = RoundedCornerShape(999.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("active_call_minimize_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = palette.iconPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(stringResource(R.string.connectivity_call_minimize), color = palette.textPrimary)
                                }
                            }
                        }

                        // Pulsing Caller Avatar Emblem
                        Box(
                            modifier = Modifier.size(116.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val haloColor = if (isRinging) Color(0xFF4CD97B) else palette.accent
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val r = (size.minDimension / 2f) * if (isRinging) pulseScale.coerceAtMost(1f) else 0.92f
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(haloColor.copy(alpha = 0.34f), Color.Transparent),
                                        center = Offset(size.width / 2f, size.height / 2f),
                                        radius = r
                                    ),
                                    radius = r
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(84.dp)
                                    .clip(CircleShape)
                                    .background(palette.panelElevated)
                                    .border(2.dp, haloColor.copy(alpha = 0.72f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (callState.callerName.isNotBlank()) {
                                    Text(
                                        text = callState.callerName.take(1).uppercase(),
                                        style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                                        color = palette.textPrimary
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Person,
                                        contentDescription = null,
                                        tint = palette.iconPrimary,
                                        modifier = Modifier.size(40.dp)
                                    )
                                }
                            }
                        }

                        // Caller Name, Number & Status / Duration
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = callState.displayCaller,
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 30.sp
                                ),
                                color = palette.textPrimary,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("call_overlay_caller_name")
                            )

                            if (callState.callerName.isNotBlank() && callState.phoneNumber.isNotBlank()) {
                                Text(
                                    text = callState.phoneNumber,
                                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                    color = palette.textSecondary,
                                    modifier = Modifier.testTag("call_overlay_phone_number")
                                )
                            }

                            val statusLabel = when (callState.phase) {
                                CallPhase.RINGING_INCOMING -> stringResource(R.string.connectivity_call_incoming)
                                CallPhase.DIALING -> stringResource(R.string.connectivity_call_dialing)
                                CallPhase.ACTIVE -> ContactsCallLogRepository.formatCallDuration(callState.durationSeconds)
                                CallPhase.IDLE -> ""
                            }
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.Medium
                                ),
                                color = if (isRinging) Color(0xFF4CD97B) else palette.accent,
                                modifier = Modifier.testTag("call_overlay_status_text")
                            )
                        }

                        Spacer(Modifier.height(4.dp))

                        // Large Automotive Call Action Controls
                        if (isRinging) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(20.dp)
                            ) {
                                Button(
                                    onClick = {
                                        playUiClick()
                                        onDeclineOrEnd()
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFFD93848),
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(72.dp)
                                        .testTag("incoming_call_decline_button")
                                ) {
                                    Icon(Icons.Rounded.CallEnd, contentDescription = null, modifier = Modifier.size(28.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = stringResource(R.string.connectivity_call_decline),
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                }

                                Button(
                                    onClick = {
                                        playUiClick()
                                        onAnswer()
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF1DB954),
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(72.dp)
                                        .testTag("incoming_call_answer_button")
                                ) {
                                    Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(28.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = stringResource(R.string.connectivity_call_answer),
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        playUiClick()
                                        onToggleMute()
                                    },
                                    border = BorderStroke(
                                        1.2.dp,
                                        if (callState.isMuted) Color(0xFFFFB74D) else palette.borderSubtle
                                    ),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (callState.isMuted) {
                                            Color(0xFFFFB74D).copy(alpha = 0.18f)
                                        } else {
                                            palette.panelElevated
                                        }
                                    ),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(66.dp)
                                        .testTag("active_call_mute_button")
                                ) {
                                    Icon(
                                        imageVector = if (callState.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                        contentDescription = null,
                                        tint = if (callState.isMuted) Color(0xFFFFB74D) else palette.iconPrimary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (callState.isMuted) {
                                            stringResource(R.string.connectivity_call_muted)
                                        } else {
                                            stringResource(R.string.connectivity_call_mute)
                                        },
                                        color = if (callState.isMuted) Color(0xFFFFB74D) else palette.textPrimary,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        playUiClick()
                                        onToggleSpeaker()
                                    },
                                    border = BorderStroke(
                                        1.2.dp,
                                        if (callState.isSpeakerOn) palette.accent else palette.borderSubtle
                                    ),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (callState.isSpeakerOn) {
                                            palette.accent.copy(alpha = 0.18f)
                                        } else {
                                            palette.panelElevated
                                        }
                                    ),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(66.dp)
                                        .testTag("active_call_speaker_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                        contentDescription = null,
                                        tint = if (callState.isSpeakerOn) palette.accent else palette.iconPrimary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.connectivity_call_speaker),
                                        color = if (callState.isSpeakerOn) palette.accent else palette.textPrimary,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }

                                Button(
                                    onClick = {
                                        playUiClick()
                                        onDeclineOrEnd()
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFFD93848),
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .weight(1.25f)
                                        .height(66.dp)
                                        .testTag("active_call_end_button")
                                ) {
                                    Icon(Icons.Rounded.CallEnd, contentDescription = null, modifier = Modifier.size(26.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.connectivity_call_end),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
