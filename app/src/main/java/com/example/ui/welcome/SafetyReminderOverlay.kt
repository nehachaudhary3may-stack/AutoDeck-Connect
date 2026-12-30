package com.example.ui.welcome

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.theme.OemAccentBlue
import com.example.ui.theme.OemAccentBlueContainer
import com.example.ui.theme.OemBorderSubtle
import com.example.ui.theme.OemMutedIce
import com.example.ui.theme.OemNavyCanvasBottom
import com.example.ui.theme.OemNavyDeep
import com.example.ui.theme.OemPanelBottom
import com.example.ui.theme.OemPanelElevated
import com.example.ui.theme.OemPanelTop
import com.example.ui.theme.OemPureWhite

/**
 * STAGE 3 — DRIVER SAFETY REMINDER
 *
 * Displayed strictly AFTER Stage 2 (Welcome Animation) has completely finished.
 * Uses the AutoDeck dark-purple Hyundai-inspired design language, subtle shield emblem,
 * clean automotive typography, optional offline TTS voice status indicator, and a large
 * touch-friendly Continue control to proceed to Stage 4 (Home Screen).
 */
@Composable
fun SafetyReminderOverlay(
    isVoiceReading: Boolean,
    onContinueToHome: () -> Unit,
    modifier: Modifier = Modifier,
    customNote: String = ""
) {
    val playUiClick = LocalUiSoundFeedback.current

    BackHandler(onBack = onContinueToHome)

    val absorbInteraction = remember { MutableInteractionSource() }
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(OemNavyDeep, OemNavyCanvasBottom)))
            .clickable(
                interactionSource = absorbInteraction,
                indication = null,
                onClick = {}
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 18.dp)
            .testTag("stage3_safety_reminder_overlay"),
        contentAlignment = Alignment.Center
    ) {
        val isCompactHeight = maxHeight < 440.dp
        val bodyFontSize = if (isCompactHeight) 16.sp else 19.sp
        val closingFontSize = if (isCompactHeight) 17.sp else 20.sp

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = OemPanelTop,
            border = BorderStroke(1.dp, OemBorderSubtle),
            shadowElevation = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 820.dp)
        ) {
            Column(
                modifier = Modifier
                    .background(Brush.verticalGradient(listOf(OemPanelTop, OemPanelBottom)))
                    .verticalScroll(rememberScrollState())
                    .padding(
                        horizontal = if (isCompactHeight) 24.dp else 40.dp,
                        vertical = if (isCompactHeight) 18.dp else 28.dp
                    ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header row: Subtle Hyundai mark + Safety Shield icon + Title
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (isCompactHeight) 46.dp else 54.dp)
                            .clip(CircleShape)
                            .background(OemPanelElevated)
                            .border(
                                BorderStroke(1.2.dp, OemAccentBlue.copy(alpha = 0.55f)),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.shield(filled = true),
                            contentDescription = stringResource(R.string.cd_safety_shield),
                            tint = OemAccentBlue,
                            modifier = Modifier.size(if (isCompactHeight) 25.dp else 30.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column {
                        Text(
                            text = stringResource(R.string.safety_reminder_title),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontSize = if (isCompactHeight) 20.sp else 24.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.2.sp
                            ),
                            color = OemPureWhite,
                            modifier = Modifier.testTag("stage3_safety_title")
                        )
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    Image(
                        painter = painterResource(id = R.drawable.ambient_hyundai_logo),
                        contentDescription = stringResource(R.string.cd_ambient_logo),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .height(if (isCompactHeight) 24.dp else 30.dp)
                            .graphicsLayer { alpha = 0.85f }
                    )
                }

                Spacer(modifier = Modifier.height(if (isCompactHeight) 12.dp else 18.dp))
                OemHorizontalAccentDivider()
                Spacer(modifier = Modifier.height(if (isCompactHeight) 14.dp else 22.dp))

                // Exact Driver Safety Reminder Message (3 clear, easy-to-read paragraphs)
                Text(
                    text = stringResource(R.string.safety_reminder_paragraph_1),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = bodyFontSize,
                        lineHeight = bodyFontSize * 1.42f,
                        fontWeight = FontWeight.Normal
                    ),
                    color = OemPureWhite.copy(alpha = 0.94f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stage3_safety_paragraph_1")
                )

                Spacer(modifier = Modifier.height(if (isCompactHeight) 12.dp else 18.dp))

                Text(
                    text = stringResource(R.string.safety_reminder_paragraph_2),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontSize = bodyFontSize,
                        lineHeight = bodyFontSize * 1.42f,
                        fontWeight = FontWeight.Normal
                    ),
                    color = OemPureWhite.copy(alpha = 0.90f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stage3_safety_paragraph_2")
                )

                Spacer(modifier = Modifier.height(if (isCompactHeight) 12.dp else 18.dp))

                Text(
                    text = stringResource(R.string.safety_reminder_paragraph_3),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = closingFontSize,
                        lineHeight = closingFontSize * 1.35f,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.2.sp
                    ),
                    color = OemPureWhite,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stage3_safety_paragraph_3")
                )

                if (customNote.isNotBlank()) {
                    Spacer(modifier = Modifier.height(if (isCompactHeight) 10.dp else 14.dp))
                    Surface(
                        color = OemAccentBlueContainer.copy(alpha = 0.42f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, OemAccentBlue.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = customNote.trim(),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.Medium
                            ),
                            color = OemMutedIce,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .testTag("stage3_safety_custom_note")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(if (isCompactHeight) 16.dp else 24.dp))

                // Bottom row: subtle voice status indicator (if reading aloud) + Continue button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (isVoiceReading) {
                        Surface(
                            color = OemAccentBlueContainer.copy(alpha = 0.60f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, OemAccentBlue.copy(alpha = 0.40f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaVehicleMediaGlyphs.volume(muted = false),
                                    contentDescription = null,
                                    tint = OemAccentBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.safety_reminder_voice_badge),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = OemPureWhite
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    val btnInteraction = remember { MutableInteractionSource() }
                    val btnPressed by btnInteraction.collectIsPressedAsState()
                    val btnScale by animateFloatAsState(
                        targetValue = if (btnPressed) 0.96f else 1f,
                        animationSpec = spring(stiffness = Spring.StiffnessMedium),
                        label = "safety_continue_scale"
                    )
                    Button(
                        onClick = {
                            playUiClick()
                            onContinueToHome()
                        },
                        interactionSource = btnInteraction,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = OemAccentBlue,
                            contentColor = OemPureWhite
                        ),
                        contentPadding = PaddingValues(horizontal = 28.dp, vertical = 14.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .graphicsLayer {
                                scaleX = btnScale
                                scaleY = btnScale
                            }
                            .testTag("stage3_continue_button")
                    ) {
                        Text(
                            text = stringResource(R.string.safety_reminder_acknowledge),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }
            }
        }
    }
}
