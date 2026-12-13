package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.system.LocalUiSoundFeedback
import com.example.system.VolumeUiState
import com.example.ui.theme.LocalAutoDeckTheme
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Floating OEM media volume popup anchored above the bottom-right speaker button.
 * Styled dynamically with the active [LocalAutoDeckTheme].
 */
@Composable
fun VolumePopupOverlay(
    visible: Boolean,
    volumeState: VolumeUiState,
    onVolumePercentChange: (Int) -> Unit,
    onToggleMute: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    var interactionCounter by remember { mutableIntStateOf(0) }

    LaunchedEffect(visible, interactionCounter) {
        if (visible) {
            delay(4000L)
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.94f, animationSpec = tween(160)),
        exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.95f, animationSpec = tween(150)),
        modifier = modifier.fillMaxSize()
    ) {
        val scrimInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = scrimInteraction,
                    indication = null,
                    onClick = onDismiss
                )
        ) {
            val cardInteraction = remember { MutableInteractionSource() }
            Surface(
                color = palette.panelElevated,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, palette.borderSubtle),
                shadowElevation = 12.dp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 24.dp, bottom = 72.dp)
                    .widthIn(min = 290.dp, max = 380.dp)
                    .clickable(
                        interactionSource = cardInteraction,
                        indication = null,
                        onClick = { interactionCounter += 1 }
                    )
                    .testTag("volume_popup_card")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButton(
                        onClick = {
                            playUiClick()
                            interactionCounter += 1
                            onToggleMute()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("volume_mute_button")
                    ) {
                        val icon = when {
                            volumeState.isMuted || volumeState.volumePercent == 0 ->
                                Icons.AutoMirrored.Rounded.VolumeOff
                            volumeState.volumePercent < 45 ->
                                Icons.AutoMirrored.Rounded.VolumeDown
                            else ->
                                Icons.AutoMirrored.Rounded.VolumeUp
                        }
                        Icon(
                            imageVector = icon,
                            contentDescription = stringResource(R.string.cd_volume_mute),
                            tint = if (volumeState.isMuted) palette.textSecondary else palette.iconPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    Slider(
                        value = volumeState.volumePercent.toFloat(),
                        onValueChange = { raw ->
                            interactionCounter += 1
                            onVolumePercentChange(raw.roundToInt())
                        },
                        valueRange = 0f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = palette.iconPrimary,
                            activeTrackColor = palette.accent,
                            inactiveTrackColor = palette.sliderTrackBg
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("volume_slider")
                    )

                    Text(
                        text = "${volumeState.volumePercent}%",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.textPrimary,
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        modifier = Modifier
                            .width(48.dp)
                            .testTag("volume_percent_text")
                    )
                }
            }
        }
    }
}
