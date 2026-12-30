package com.example.ui.motion

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemPanelCard
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.theme.LocalAutoDeckTheme

/**
 * Settings card allowing users to tune AutoDeck's lightweight 3D Interface & Motion
 * effects or switch directly to Reduced Animation mode for older Android 10 head units.
 */
@Composable
fun MotionSettingsSection(
    config: AutoDeckMotionConfig,
    onConfigChange: (AutoDeckMotionConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    var showPreviewPanel by remember { mutableStateOf(false) }

    OemPanelCard(
        cornerRadius = 18.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("motion_settings_section")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.layers(filled = true),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "3D Interface & Motion",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Lightweight GPU depth effects, transitions & reduced-animation fallback",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            }

            // Motion Profile Selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MotionProfile.entries.forEach { profile ->
                    val selected = config.profile == profile
                    Surface(
                        onClick = {
                            playUiClick()
                            onConfigChange(config.copy(profile = profile))
                        },
                        shape = RoundedCornerShape(50),
                        color = if (selected) palette.accentContainer else palette.panelElevated,
                        border = BorderStroke(1.dp, if (selected) palette.accent else palette.borderSubtle),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("motion_profile_${profile.key}")
                    ) {
                        Text(
                            text = profile.label,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (selected) palette.accent else palette.textPrimary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            maxLines = 1
                        )
                    }
                }
            }

            Text(
                text = config.profile.description,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )

            // Granular lightweight toggles
            MotionToggleRow(
                title = "Card Depth & Bevel",
                subtitle = "Crisp top-edge glass rim and subtle spring press depth",
                checked = config.effectiveCardDepth,
                enabled = !config.isReducedMotion,
                testTag = "motion_card_depth_switch",
                onCheckedChange = { checked ->
                    playUiClick()
                    onConfigChange(config.copy(cardDepthEnabled = checked))
                }
            )
            MotionToggleRow(
                title = "3D Screen Transitions",
                subtitle = "Smooth horizontal depth slide and scale when changing screens",
                checked = config.effectiveScreen3d,
                enabled = !config.isReducedMotion,
                testTag = "motion_screen_transitions_switch",
                onCheckedChange = { checked ->
                    playUiClick()
                    onConfigChange(config.copy(screenTransitions3dEnabled = checked))
                }
            )
            MotionToggleRow(
                title = "Optional Parallax Effect",
                subtitle = "Subtle background shift when gravity/tilt sensor is available (3D Cockpit only)",
                checked = config.effectiveParallax,
                enabled = config.profile == MotionProfile.IMMERSIVE_3D,
                testTag = "motion_parallax_switch",
                onCheckedChange = { checked ->
                    playUiClick()
                    onConfigChange(config.copy(parallaxEnabled = checked))
                }
            )

            // Live Feature Panel Preview
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Transition speed: ${config.transitionDurationMs} ms • Zero blur overhead",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        showPreviewPanel = !showPreviewPanel
                    },
                    border = BorderStroke(1.dp, palette.accent),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("motion_preview_panel_button")
                ) {
                    Text(if (showPreviewPanel) "Close Preview" else "Preview Panel", maxLines = 1)
                }
            }

            AutoDeckAnimatedPanel(
                visible = showPreviewPanel,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.accentContainer.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("motion_preview_panel_content")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.checkCircle(filled = true),
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(2.dp))
                        Text(
                            text = "Active profile: ${config.profile.label}. Feature panels animate using lightweight GPU transforms without blur.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MotionToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (enabled) palette.textPrimary else palette.textSecondary.copy(alpha = 0.65f)
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary.copy(alpha = if (enabled) 1f else 0.65f)
            )
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = palette.accent),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag(testTag)
        )
    }
}
