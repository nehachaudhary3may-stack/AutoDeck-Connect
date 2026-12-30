package com.example.ui.dashboard

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.widgets.WidgetClockMusicPolicy

/**
 * Unified Widget Settings dialog accessible straight from the first home screen primary widget.
 * Exposes all Part 6 controls backed by real state & persistence.
 */
@Composable
fun HomeWidgetSettingsDialog(
    clockMusicPolicy: WidgetClockMusicPolicy,
    layoutConfig: HomePage1LayoutConfig,
    onOpenClockStudio: () -> Unit,
    onOpenMusicStudio: () -> Unit,
    onEnterEditLayout: () -> Unit,
    onOpenWidgetLibrary: () -> Unit,
    onUpdateClockMusicPolicy: (WidgetClockMusicPolicy) -> Unit,
    onRestoreHiddenCards: () -> Unit,
    onResetDefaultLayout: () -> Unit,
    onDismiss: () -> Unit,
    onOpenLayoutSwitcher: (() -> Unit)? = null,
    onOpenDashboardStudio: (() -> Unit)? = null
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        title = {
            Text(
                text = "Widget Settings",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SettingsActionTile(
                        label = "Clock Studio",
                        icon = AutoDeckKiaVehicleMediaGlyphs.clock(filled = true),
                        testTag = "widget_settings_clock_studio",
                        onClick = { playUiClick(); onDismiss(); onOpenClockStudio() },
                        modifier = Modifier.weight(1f)
                    )
                    SettingsActionTile(
                        label = "Music Studio",
                        icon = AutoDeckKiaVehicleMediaGlyphs.musicNote(filled = true),
                        testTag = "widget_settings_music_studio",
                        onClick = { playUiClick(); onDismiss(); onOpenMusicStudio() },
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SettingsActionTile(
                        label = "Edit Layout",
                        icon = AutoDeckKiaNavGlyphs.edit(),
                        testTag = "widget_settings_edit_layout",
                        onClick = { playUiClick(); onDismiss(); onEnterEditLayout() },
                        modifier = Modifier.weight(1f)
                    )
                    SettingsActionTile(
                        label = "Widget Library",
                        icon = AutoDeckKiaNavGlyphs.widgets(),
                        testTag = "widget_settings_open_library",
                        onClick = { playUiClick(); onDismiss(); onOpenWidgetLibrary() },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (onOpenLayoutSwitcher != null) {
                    SettingsActionTile(
                        label = "Switch Layout Preset",
                        icon = AutoDeckKiaNavGlyphs.layers(),
                        testTag = "widget_settings_layout_switcher",
                        onClick = { playUiClick(); onDismiss(); onOpenLayoutSwitcher() },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (onOpenDashboardStudio != null) {
                    SettingsActionTile(
                        label = "Open Dashboard Studio",
                        icon = AutoDeckKiaNavGlyphs.gridApps(),
                        testTag = "widget_settings_dashboard_studio",
                        onClick = { playUiClick(); onDismiss(); onOpenDashboardStudio() },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (layoutConfig.hiddenCards.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { playUiClick(); onRestoreHiddenCards() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("widget_settings_restore_hidden")
                    ) {
                        Icon(AutoDeckKiaNavGlyphs.add(), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Restore ${layoutConfig.hiddenCards.size} Hidden Shortcut(s)")
                    }
                }

                // Auto Clock/Music switching toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Automatic Clock ↔ Music",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Switch to Music when playback starts, return to Clock after stop delay.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                    Switch(
                        checked = clockMusicPolicy.autoSwapEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateClockMusicPolicy(clockMusicPolicy.copy(autoSwapEnabled = enabled))
                        },
                        modifier = Modifier.testTag("widget_settings_auto_switch")
                    )
                }

                // Delay options
                Text(
                    text = "Return to Clock Delay",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textPrimary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WidgetClockMusicPolicy.DELAY_OPTIONS_SECONDS.forEach { sec ->
                        val selected = clockMusicPolicy.stopReturnDelaySeconds == sec
                        Surface(
                            onClick = {
                                playUiClick()
                                onUpdateClockMusicPolicy(clockMusicPolicy.copy(stopReturnDelaySeconds = sec))
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) palette.accentContainer else palette.panelElevated,
                            border = BorderStroke(1.dp, if (selected) palette.accent else palette.borderSubtle),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("widget_settings_delay_${sec}s")
                        ) {
                            Text(
                                text = "${sec}s",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) palette.accent else palette.textPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                TextButton(
                    onClick = { playUiClick(); onResetDefaultLayout(); onDismiss() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("widget_settings_reset_layout")
                ) {
                    Icon(AutoDeckKiaNavGlyphs.restore(), contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Restore Default Layout")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { playUiClick(); onDismiss() },
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = palette.onAccent)
            ) {
                Text("Done")
            }
        }
    )
}

@Composable
private fun SettingsActionTile(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = palette.panelElevated,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary,
                maxLines = 1
            )
        }
    }
}
