package com.example.ui.widgets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.theme.LocalAutoDeckTheme

/**
 * Full-screen landscape-friendly Clock Studio modal for choosing from the 6 OEM-inspired
 * analog clock styles and customizing every visual attribute with live device-time preview.
 */
@Composable
fun ClockStudioDialog(
    initialConfig: AnalogClockStyleConfig,
    onApply: (AnalogClockStyleConfig) -> Unit,
    onDismiss: () -> Unit,
    onOpenClockGallery: (() -> Unit)? = null
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    var draft by remember(initialConfig) { mutableStateOf(initialConfig.sanitized()) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = palette.panelMid,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, palette.borderSubtle),
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 18.dp)
                .testTag("clock_studio_dialog")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Clock Studio",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    if (onOpenClockGallery != null) {
                        OutlinedButton(
                            onClick = {
                                playUiClick()
                                onOpenClockGallery()
                            },
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("clock_studio_open_gallery_button")
                        ) {
                            Text("Clock Gallery (21)", maxLines = 1, color = palette.accent)
                        }
                    }
                    TextButton(
                        onClick = {
                            playUiClick()
                            draft = AnalogClockStyleConfig()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("clock_studio_restore_default")
                    ) {
                        Icon(AutoDeckKiaNavGlyphs.restore(), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Restore Default")
                    }
                    OutlinedButton(
                        onClick = {
                            playUiClick()
                            onDismiss()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("clock_studio_cancel")
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            playUiClick()
                            onApply(draft.sanitized())
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("clock_studio_apply")
                    ) {
                        Text("Apply")
                    }
                    IconButton(
                        onClick = { playUiClick(); onDismiss() },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(AutoDeckKiaNavGlyphs.close(), contentDescription = "Close", tint = palette.textSecondary)
                    }
                }

                // Split landscape content: Left = Live Preview | Right = Styles & Controls
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    // Live preview card
                    Box(
                        modifier = Modifier
                            .weight(0.42f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                Brush.verticalGradient(listOf(palette.panelTop, palette.panelBottom))
                            )
                            .border(BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f)), RoundedCornerShape(18.dp))
                            .padding(14.dp)
                            .testTag("clock_studio_preview"),
                        contentAlignment = Alignment.Center
                    ) {
                        AnalogClockWidgetFace(
                            showDigitalReadout = true,
                            styleConfig = draft,
                            heroLayout = true
                        )
                        Text(
                            text = draft.preset.displayName,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.accent,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(4.dp)
                        )
                    }

                    // Customization panel
                    Column(
                        modifier = Modifier
                            .weight(0.58f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StudioSectionLabel("Clock Styles (6 Presets)")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AnalogClockPreset.entries.forEach { preset ->
                                val selected = draft.preset == preset
                                Surface(
                                    onClick = {
                                        playUiClick()
                                        draft = AnalogClockStyleConfig.forPreset(preset)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) palette.accentContainer else palette.panelElevated,
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) palette.accent else palette.borderSubtle
                                    ),
                                    modifier = Modifier
                                        .width(156.dp)
                                        .minimumInteractiveComponentSize()
                                        .testTag("clock_preset_${preset.key}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = preset.displayName,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (selected) palette.accent else palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = preset.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        StudioSectionLabel("Clock Face Style")
                        StudioChipRow(
                            items = ClockFaceStyle.entries,
                            selected = draft.faceStyle,
                            label = { it.label },
                            tagPrefix = "clock_face_",
                            keyOf = { it.key },
                            onSelect = { playUiClick(); draft = draft.copy(faceStyle = it) }
                        )

                        StudioSectionLabel("Hour Hand Style")
                        StudioChipRow(
                            items = ClockHandStyle.entries,
                            selected = draft.hourHandStyle,
                            label = { it.label },
                            tagPrefix = "clock_hour_hand_",
                            keyOf = { it.key },
                            onSelect = { playUiClick(); draft = draft.copy(hourHandStyle = it) }
                        )

                        StudioSectionLabel("Minute Hand Style")
                        StudioChipRow(
                            items = ClockHandStyle.entries,
                            selected = draft.minuteHandStyle,
                            label = { it.label },
                            tagPrefix = "clock_minute_hand_",
                            keyOf = { it.key },
                            onSelect = { playUiClick(); draft = draft.copy(minuteHandStyle = it) }
                        )

                        StudioSectionLabel("Hour Markers")
                        StudioChipRow(
                            items = ClockMarkerStyle.entries,
                            selected = draft.hourMarkersStyle,
                            label = { it.label },
                            tagPrefix = "clock_marker_",
                            keyOf = { it.key },
                            onSelect = { playUiClick(); draft = draft.copy(hourMarkersStyle = it) }
                        )

                        StudioSectionLabel("Appearance")
                        StudioChipRow(
                            items = ClockAppearanceMode.entries,
                            selected = draft.appearanceMode,
                            label = { it.label },
                            tagPrefix = "clock_appearance_",
                            keyOf = { it.key },
                            onSelect = { playUiClick(); draft = draft.copy(appearanceMode = it) }
                        )

                        StudioSectionLabel("Background Colour")
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ClockColorChoice.entries.forEach { choice ->
                                val selected = draft.backgroundColorChoice == choice
                                Surface(
                                    onClick = { playUiClick(); draft = draft.copy(backgroundColorChoice = choice) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) palette.accentContainer else palette.panelElevated,
                                    border = BorderStroke(1.dp, if (selected) palette.accent else palette.borderSubtle),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("clock_bg_${choice.key}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(choice.toColorOrNull() ?: palette.panelTop)
                                                .border(1.dp, palette.borderSubtle, CircleShape)
                                        )
                                        Text(
                                            text = choice.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) palette.accent else palette.textPrimary
                                        )
                                    }
                                }
                            }
                        }

                        StudioSectionLabel("Accent Colour")
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ClockAccentChoice.entries.forEach { choice ->
                                val selected = draft.accentColorChoice == choice
                                Surface(
                                    onClick = { playUiClick(); draft = draft.copy(accentColorChoice = choice) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) palette.accentContainer else palette.panelElevated,
                                    border = BorderStroke(1.dp, if (selected) palette.accent else palette.borderSubtle),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("clock_accent_${choice.key}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(choice.toColorOrNull() ?: palette.accent)
                                        )
                                        Text(
                                            text = choice.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) palette.accent else palette.textPrimary
                                        )
                                    }
                                }
                            }
                        }

                        // Toggles
                        StudioToggleRow(
                            label = "Show Second Hand",
                            checked = draft.showSecondHand,
                            testTag = "clock_toggle_second_hand",
                            onCheckedChange = { draft = draft.copy(showSecondHand = it) }
                        )
                        StudioToggleRow(
                            label = "Show Numbers",
                            checked = draft.showNumbers,
                            testTag = "clock_toggle_numbers",
                            onCheckedChange = { draft = draft.copy(showNumbers = it) }
                        )
                        StudioToggleRow(
                            label = "24-Hour Digital Readout",
                            checked = draft.use24HourFormat,
                            testTag = "clock_toggle_24h",
                            onCheckedChange = { draft = draft.copy(use24HourFormat = it) }
                        )

                        // Clock size slider
                        Column {
                            Text(
                                text = "Clock Size: ${draft.clockSizePercent}%",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.textPrimary
                            )
                            Slider(
                                value = draft.clockSizePercent.toFloat(),
                                onValueChange = { draft = draft.copy(clockSizePercent = it.toInt()) },
                                valueRange = 70f..120f,
                                modifier = Modifier.testTag("clock_size_slider")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioSectionLabel(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        color = LocalAutoDeckTheme.current.textSecondary
    )
}

@Composable
private fun <T> StudioChipRow(
    items: List<T>,
    selected: T,
    label: (T) -> String,
    tagPrefix: String,
    keyOf: (T) -> String,
    onSelect: (T) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { item ->
            val isSel = item == selected
            Surface(
                onClick = { onSelect(item) },
                shape = RoundedCornerShape(10.dp),
                color = if (isSel) palette.accentContainer else palette.panelElevated,
                border = BorderStroke(1.dp, if (isSel) palette.accent else palette.borderSubtle),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("$tagPrefix${keyOf(item)}")
            ) {
                Text(
                    text = label(item),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal
                    ),
                    color = if (isSel) palette.accent else palette.textPrimary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun StudioToggleRow(
    label: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
