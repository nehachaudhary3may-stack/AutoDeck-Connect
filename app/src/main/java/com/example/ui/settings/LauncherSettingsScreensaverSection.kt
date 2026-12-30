package com.example.ui.settings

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
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.LauncherPreferences
import com.example.system.LocalUiSoundFeedback
import com.example.ui.ambient.DynamicClockStyle
import com.example.ui.ambient.ScreensaverThemeMode
import com.example.ui.components.OemPanelCard
import com.example.ui.theme.LocalAutoDeckTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScreensaverSettingsSection(
    preferences: LauncherPreferences,
    onSelectClockStyle: (DynamicClockStyle) -> Unit,
    onSelectThemeMode: (ScreensaverThemeMode) -> Unit,
    onTapToExitChange: (Boolean) -> Unit,
    onShowSecondsChange: (Boolean) -> Unit,
    onPreviewScreensaverClick: () -> Unit,
    onOpenScreensaverStudioClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    OemPanelCard(
        cornerRadius = 16.dp,
        modifier = modifier.testTag("settings_screensaver_section")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.clock(),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_section_screensaver),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    Text(
                        text = preferences.screensaverClockStyle.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onPreviewScreensaverClick()
                    },
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.accent),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("settings_screensaver_preview_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.play(),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text = stringResource(R.string.screensaver_preview_cta), maxLines = 1)
                }
            }

            if (onOpenScreensaverStudioClick != null) {
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onOpenScreensaverStudioClick()
                    },
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_screensaver_open_studio_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.clock(),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${stringResource(R.string.screensaver_open_studio)} — Analog, Minimalist, Photo & Timer",
                        maxLines = 1
                    )
                }
            }

            // Clock style selection
            Text(
                text = stringResource(R.string.screensaver_style_label),
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DynamicClockStyle.entries.forEach { style ->
                    val selected = preferences.screensaverClockStyle == style
                    FilterChip(
                        selected = selected,
                        onClick = {
                            playUiClick()
                            onSelectClockStyle(style)
                        },
                        label = { Text(text = style.displayName, maxLines = 1) },
                        shape = RoundedCornerShape(10.dp),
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
                        modifier = Modifier.testTag("settings_screensaver_style_${style.key}")
                    )
                }
            }

            // Dark / Beige / Match Theme
            Text(
                text = stringResource(R.string.screensaver_theme_label),
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ScreensaverThemeMode.entries.forEach { mode ->
                    val selected = preferences.screensaverThemeMode == mode
                    FilterChip(
                        selected = selected,
                        onClick = {
                            playUiClick()
                            onSelectThemeMode(mode)
                        },
                        label = { Text(text = mode.displayName, maxLines = 1) },
                        shape = RoundedCornerShape(10.dp),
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
                        modifier = Modifier.testTag("settings_screensaver_theme_${mode.key}")
                    )
                }
            }

            // Tap-to-Exit toggle
            ScreensaverSwitchRow(
                title = stringResource(R.string.screensaver_tap_exit_title),
                subtitle = stringResource(R.string.screensaver_tap_exit_desc),
                checked = preferences.screensaverTapToExit,
                onCheckedChange = {
                    playUiClick()
                    onTapToExitChange(it)
                },
                testTag = "settings_screensaver_tap_exit_switch"
            )

            // Live Seconds toggle
            ScreensaverSwitchRow(
                title = stringResource(R.string.screensaver_seconds_title),
                subtitle = stringResource(R.string.screensaver_seconds_desc),
                checked = preferences.screensaverShowSeconds,
                onCheckedChange = {
                    playUiClick()
                    onShowSecondsChange(it)
                },
                testTag = "settings_screensaver_seconds_switch"
            )
        }
    }
}

@Composable
private fun ScreensaverSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary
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
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = palette.accent,
                uncheckedThumbColor = palette.textSecondary,
                uncheckedTrackColor = palette.panelElevated,
                uncheckedBorderColor = palette.borderSubtle
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
