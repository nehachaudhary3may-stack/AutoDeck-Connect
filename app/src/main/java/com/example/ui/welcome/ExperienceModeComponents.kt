package com.example.ui.welcome

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.startup.StartupAnimationPlaybackMode
import com.example.startup.StartupAnimationStyle
import com.example.startup.StartupBackgroundStyle
import com.example.startup.StartupDashboardTransitionStyle
import com.example.startup.StartupExperienceConfig
import com.example.startup.StartupThemeExperienceProfile
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme

/**
 * Controls enabling, minimizing, disabling, or skipping startup animations
 * plus the smooth transition entering the main dashboard.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExperienceModePlaybackAndTransitionCard(
    config: StartupExperienceConfig,
    onConfigChange: (StartupExperienceConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val effectiveMode = config.effectivePlaybackMode

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.panelTop,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .testTag("experience_playback_transition_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.experience_mode_playback_header),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                val timingLabel = when (effectiveMode) {
                    StartupAnimationPlaybackMode.SKIP -> "Instant Home"
                    StartupAnimationPlaybackMode.DISABLED -> "0 ms anim"
                    else -> "${config.effectiveAnimationDurationMs()} ms"
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = palette.accentContainer.copy(alpha = 0.48f),
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = timingLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.accent,
                        modifier = Modifier
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("experience_timing_badge")
                    )
                }
            }

            Text(
                text = stringResource(R.string.experience_mode_playback_label),
                style = MaterialTheme.typography.labelLarge,
                color = palette.textSecondary
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StartupAnimationPlaybackMode.entries.forEach { mode ->
                    StartupStudioOptionChip(
                        label = mode.displayName,
                        selected = effectiveMode == mode,
                        onClick = {
                            playUiClick()
                            onConfigChange(
                                config.copy(
                                    animationPlaybackMode = mode,
                                    skipStartupEnabled = mode == StartupAnimationPlaybackMode.SKIP,
                                    activePresetId = ""
                                ).sanitized()
                            )
                        },
                        testTag = "experience_playback_mode_${mode.key}"
                    )
                }
            }

            Text(
                text = effectiveMode.description,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )

            HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.6f))

            Text(
                text = stringResource(R.string.experience_mode_transition_label),
                style = MaterialTheme.typography.labelLarge,
                color = palette.textSecondary
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StartupDashboardTransitionStyle.entries.forEach { transition ->
                    StartupStudioOptionChip(
                        label = transition.displayName,
                        selected = config.dashboardTransitionStyle == transition,
                        onClick = {
                            playUiClick()
                            onConfigChange(
                                config.copy(
                                    dashboardTransitionStyle = transition,
                                    activePresetId = ""
                                )
                            )
                        },
                        testTag = "experience_transition_${transition.key}"
                    )
                }
            }

            Text(
                text = "${config.dashboardTransitionStyle.description} (${config.dashboardTransitionStyle.durationMs} ms)",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.panelElevated.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, palette.borderSubtle.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.info(),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.experience_mode_fast_boot_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }
        }
    }
}

/**
 * Configures distinct Hyundai/Kia-inspired startup experiences for Day vs Night themes.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExperienceModeDayNightCard(
    config: StartupExperienceConfig,
    editingDayTheme: Boolean,
    currentThemeIsDay: Boolean,
    onSelectEditingTheme: (Boolean) -> Unit,
    onConfigChange: (StartupExperienceConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    val activeProfile: StartupThemeExperienceProfile =
        if (editingDayTheme) config.dayProfile else config.nightProfile

    val updateActiveProfile: ((StartupThemeExperienceProfile) -> StartupThemeExperienceProfile) -> Unit =
        { transform ->
            val updated = transform(activeProfile)
            onConfigChange(
                if (editingDayTheme) {
                    config.copy(dayProfile = updated, activePresetId = "")
                } else {
                    config.copy(nightProfile = updated, activePresetId = "")
                }
            )
        }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = palette.textPrimary,
        unfocusedTextColor = palette.textPrimary,
        cursorColor = palette.accent,
        focusedBorderColor = palette.accent,
        unfocusedBorderColor = palette.borderSubtle,
        focusedContainerColor = palette.panelElevated.copy(alpha = 0.55f),
        unfocusedContainerColor = palette.panelElevated.copy(alpha = 0.3f),
        focusedLabelColor = palette.accent,
        unfocusedLabelColor = palette.textSecondary
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.panelTop,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .testTag("experience_day_night_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.experience_mode_day_night_header),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )

            StartupStudioToggleRow(
                title = stringResource(R.string.experience_mode_day_night_title),
                subtitle = stringResource(R.string.experience_mode_day_night_desc),
                checked = config.dayNightExperienceEnabled,
                onCheckedChange = { enabled ->
                    playUiClick()
                    onConfigChange(config.copy(dayNightExperienceEnabled = enabled, activePresetId = ""))
                },
                testTag = "experience_day_night_toggle"
            )

            Text(
                text = stringResource(
                    if (currentThemeIsDay) R.string.experience_mode_active_hint_day
                    else R.string.experience_mode_active_hint_night
                ),
                style = MaterialTheme.typography.labelMedium,
                color = palette.accent
            )

            if (config.dayNightExperienceEnabled) {
                HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.6f))

                // Day / Night segmented selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeTabPill(
                        label = stringResource(R.string.experience_mode_day_tab),
                        isDay = true,
                        selected = editingDayTheme,
                        onClick = {
                            playUiClick()
                            onSelectEditingTheme(true)
                        },
                        testTag = "experience_edit_day_tab",
                        modifier = Modifier.weight(1f)
                    )
                    ThemeTabPill(
                        label = stringResource(R.string.experience_mode_night_tab),
                        isDay = false,
                        selected = !editingDayTheme,
                        onClick = {
                            playUiClick()
                            onSelectEditingTheme(false)
                        },
                        testTag = "experience_edit_night_tab",
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = stringResource(R.string.startup_studio_animation_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StartupAnimationStyle.entries.forEach { style ->
                        StartupStudioOptionChip(
                            label = style.displayName,
                            selected = activeProfile.animationStyle == style,
                            onClick = {
                                playUiClick()
                                updateActiveProfile { it.copy(animationStyle = style) }
                            },
                            testTag = "experience_theme_anim_${style.key}"
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.startup_studio_background_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StartupBackgroundStyle.entries.forEach { bg ->
                        StartupStudioOptionChip(
                            label = bg.displayName,
                            selected = activeProfile.backgroundStyle == bg,
                            onClick = {
                                playUiClick()
                                updateActiveProfile { it.copy(backgroundStyle = bg) }
                            },
                            testTag = "experience_theme_bg_${bg.key}"
                        )
                    }
                }

                OutlinedTextField(
                    value = activeProfile.welcomeMessage,
                    onValueChange = { value ->
                        updateActiveProfile {
                            it.copy(welcomeMessage = value.take(StartupExperienceConfig.MAX_MESSAGE_LENGTH))
                        }
                    },
                    label = { Text(stringResource(R.string.experience_mode_theme_msg_label)) },
                    singleLine = true,
                    colors = textFieldColors,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("experience_theme_message_input")
                )

                OutlinedTextField(
                    value = activeProfile.subtitleMessage,
                    onValueChange = { value ->
                        updateActiveProfile {
                            it.copy(subtitleMessage = value.take(StartupExperienceConfig.MAX_SUBTITLE_LENGTH))
                        }
                    },
                    label = { Text(stringResource(R.string.experience_mode_theme_subtitle_label)) },
                    singleLine = true,
                    colors = textFieldColors,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("experience_theme_subtitle_input")
                )

                OutlinedTextField(
                    value = activeProfile.welcomeSpeechTemplate,
                    onValueChange = { value ->
                        updateActiveProfile {
                            it.copy(welcomeSpeechTemplate = value.take(StartupExperienceConfig.MAX_SPEECH_LENGTH))
                        }
                    },
                    label = { Text(stringResource(R.string.experience_mode_theme_speech_label)) },
                    singleLine = false,
                    maxLines = 2,
                    colors = textFieldColors,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("experience_theme_speech_input")
                )

                StartupStudioToggleRow(
                    title = stringResource(R.string.experience_mode_theme_hero_title),
                    subtitle = stringResource(R.string.experience_mode_theme_hero_desc),
                    checked = activeProfile.showVehicleHero,
                    onCheckedChange = { checked ->
                        playUiClick()
                        updateActiveProfile { it.copy(showVehicleHero = checked) }
                    },
                    testTag = "experience_theme_hero_toggle"
                )

                StartupStudioToggleRow(
                    title = stringResource(R.string.experience_mode_theme_video_title),
                    subtitle = stringResource(R.string.experience_mode_theme_video_desc),
                    checked = activeProfile.playWelcomeVideo,
                    onCheckedChange = { checked ->
                        playUiClick()
                        updateActiveProfile { it.copy(playWelcomeVideo = checked) }
                    },
                    testTag = "experience_theme_video_toggle"
                )
            }
        }
    }
}

@Composable
private fun ThemeTabPill(
    label: String,
    isDay: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) palette.accentContainer.copy(alpha = 0.65f) else palette.panelElevated,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) palette.accent else palette.borderSubtle
        ),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = if (isDay) AutoDeckKiaVehicleMediaGlyphs.sun(filled = selected)
                else AutoDeckKiaVehicleMediaGlyphs.moon(filled = selected),
                contentDescription = null,
                tint = if (selected) palette.accent else palette.textSecondary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (selected) palette.textPrimary else palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
