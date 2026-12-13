package com.example.ui.settings

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.system.LocalUiSoundFeedback
import com.example.ui.theme.AutoDeckPalette
import com.example.ui.theme.AutoDeckThemeEngine
import com.example.ui.theme.CustomThemeColors
import com.example.ui.theme.LocalAutoDeckTheme
import java.util.Locale

private enum class CustomColorSlot(val label: String) {
    BACKGROUND("Background"),
    CARD("Card"),
    ACCENT("Accent"),
    BUTTON("Button"),
    TEXT("Text"),
    ICON("Icon"),
    NOTIFICATION_PANEL("Notifications")
}

private val AutomotiveCuratedSwatches = listOf(
    Color(0xFF0C0726), // Deep Purple
    Color(0xFF150D44), // Purple Card
    Color(0xFF111317), // Graphite
    Color(0xFF1D2027), // Slate Card
    Color(0xFF071329), // Midnight Blue
    Color(0xFF102447), // Navy Card
    Color(0xFF1F0912), // Burgundy
    Color(0xFF351120), // Wine Card
    Color(0xFFEDE2D1), // Warm Beige
    Color(0xFFFAF5EC), // Cream Card
    Color(0xFF0A2018), // Pine Green
    Color(0xFF1B0C22), // Royal Plum
    Color(0xFFA994FF), // Lavender Accent
    Color(0xFF5EB5FF), // Sapphire Accent
    Color(0xFFF6B93B), // Diya Gold
    Color(0xFFE63038), // Sport Crimson
    Color(0xFF9C6635), // Saddle Bronze
    Color(0xFF4CD97B), // Emerald Accent
    Color(0xFFFF832B), // Amber Orange
    Color(0xFFE691AC), // Rose Gold
    Color(0xFFFFFFFF), // Pure White
    Color(0xFFF5EDE0), // Warm Ivory
    Color(0xFF2A1F16), // Espresso Text
    Color(0xFF141820)  // Obsidian Text
)

@Composable
fun CustomThemeEditorDialog(
    initialColors: CustomThemeColors,
    onCancel: () -> Unit,
    onApply: (CustomThemeColors) -> Unit
) {
    val activeTheme = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    var draft by remember(initialColors) { mutableStateOf(initialColors) }
    var selectedSlot by remember { mutableStateOf(CustomColorSlot.BACKGROUND) }

    val previewPalette = remember(draft) {
        AutoDeckThemeEngine.buildCustomPalette(draft)
    }

    val rawContrast = remember(draft) {
        AutoDeckThemeEngine.contrastRatio(draft.textColor, draft.cardColor)
    }
    val hasLowContrastWarning = rawContrast < 4.2f

    val activeSlotColor = when (selectedSlot) {
        CustomColorSlot.BACKGROUND -> draft.backgroundColor
        CustomColorSlot.CARD -> draft.cardColor
        CustomColorSlot.ACCENT -> draft.accentColor
        CustomColorSlot.BUTTON -> draft.buttonColor
        CustomColorSlot.TEXT -> draft.textColor
        CustomColorSlot.ICON -> draft.iconColor
        CustomColorSlot.NOTIFICATION_PANEL -> draft.notificationPanelColor
    }

    fun updateActiveSlot(newColor: Color) {
        val argb = newColor.toArgb().toLong() and 0xFFFFFFFFL
        draft = when (selectedSlot) {
            CustomColorSlot.BACKGROUND -> draft.copy(backgroundArgb = argb)
            CustomColorSlot.CARD -> draft.copy(cardArgb = argb)
            CustomColorSlot.ACCENT -> draft.copy(accentArgb = argb)
            CustomColorSlot.BUTTON -> draft.copy(buttonArgb = argb)
            CustomColorSlot.TEXT -> draft.copy(textArgb = argb)
            CustomColorSlot.ICON -> draft.copy(iconArgb = argb)
            CustomColorSlot.NOTIFICATION_PANEL -> draft.copy(notificationPanelArgb = argb)
        }
    }

    val hsv = remember(activeSlotColor) {
        val arr = FloatArray(3)
        AndroidColor.colorToHSV(activeSlotColor.toArgb(), arr)
        Triple(arr[0], arr[1], arr[2])
    }

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = activeTheme.panelMid,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, activeTheme.borderSubtle),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.90f)
                .testTag("custom_theme_editor_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = null,
                            tint = activeTheme.accent,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = stringResource(R.string.theme_custom_editor_title),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = activeTheme.textPrimary
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                playUiClick()
                                draft = CustomThemeColors()
                            },
                            border = BorderStroke(1.dp, activeTheme.borderSubtle),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = activeTheme.textPrimary),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("custom_theme_reset_button")
                        ) {
                            Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.theme_custom_reset))
                        }
                        IconButton(
                            onClick = {
                                playUiClick()
                                onCancel()
                            },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.theme_action_cancel),
                                tint = activeTheme.textSecondary
                            )
                        }
                    }
                }

                // Body: Left color picker + Right live preview
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Left: Slot selector, swatches, HSV sliders
                    Column(
                        modifier = Modifier
                            .weight(1.15f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // 7 customizable slots
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CustomColorSlot.entries.forEach { slot ->
                                val slotColor = when (slot) {
                                    CustomColorSlot.BACKGROUND -> draft.backgroundColor
                                    CustomColorSlot.CARD -> draft.cardColor
                                    CustomColorSlot.ACCENT -> draft.accentColor
                                    CustomColorSlot.BUTTON -> draft.buttonColor
                                    CustomColorSlot.TEXT -> draft.textColor
                                    CustomColorSlot.ICON -> draft.iconColor
                                    CustomColorSlot.NOTIFICATION_PANEL -> draft.notificationPanelColor
                                }
                                FilterChip(
                                    selected = selectedSlot == slot,
                                    onClick = {
                                        playUiClick()
                                        selectedSlot = slot
                                    },
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(slotColor)
                                                .border(1.dp, activeTheme.borderSubtle, CircleShape)
                                        )
                                    },
                                    label = { Text(slot.label, maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = activeTheme.accentContainer,
                                        selectedLabelColor = activeTheme.textPrimary,
                                        containerColor = activeTheme.panelElevated,
                                        labelColor = activeTheme.textSecondary
                                    ),
                                    modifier = Modifier.testTag("custom_slot_${slot.name.lowercase()}")
                                )
                            }
                        }

                        // Hex & active swatch readout
                        val hexString = remember(activeSlotColor) {
                            String.format(Locale.US, "#%06X", activeSlotColor.toArgb() and 0xFFFFFF)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${selectedSlot.label} Color",
                                style = MaterialTheme.typography.titleMedium,
                                color = activeTheme.textPrimary
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(activeSlotColor)
                                        .border(1.dp, activeTheme.borderSubtle, RoundedCornerShape(6.dp))
                                )
                                Text(
                                    text = hexString,
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    color = activeTheme.accent
                                )
                            }
                        }

                        // HSV Color Picker Sliders
                        ColorChannelSlider(
                            label = "Hue",
                            value = hsv.first,
                            valueRange = 0f..360f,
                            displayValue = "${hsv.first.toInt()}°",
                            accentColor = activeTheme.accent,
                            onValueChange = { newH ->
                                val c = AndroidColor.HSVToColor(floatArrayOf(newH, hsv.second.coerceAtLeast(0.05f), hsv.third.coerceAtLeast(0.08f)))
                                updateActiveSlot(Color(c))
                            }
                        )
                        ColorChannelSlider(
                            label = "Saturation",
                            value = hsv.second,
                            valueRange = 0f..1f,
                            displayValue = "${(hsv.second * 100).toInt()}%",
                            accentColor = activeTheme.accent,
                            onValueChange = { newS ->
                                val c = AndroidColor.HSVToColor(floatArrayOf(hsv.first, newS, hsv.third))
                                updateActiveSlot(Color(c))
                            }
                        )
                        ColorChannelSlider(
                            label = "Brightness",
                            value = hsv.third,
                            valueRange = 0.04f..1f,
                            displayValue = "${(hsv.third * 100).toInt()}%",
                            accentColor = activeTheme.accent,
                            onValueChange = { newV ->
                                val c = AndroidColor.HSVToColor(floatArrayOf(hsv.first, hsv.second, newV))
                                updateActiveSlot(Color(c))
                            }
                        )

                        // Quick automotive swatches
                        Text(
                            text = stringResource(R.string.theme_custom_swatches_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = activeTheme.textSecondary
                        )
                        val rows = AutomotiveCuratedSwatches.chunked(8)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            rows.forEach { rowSwatches ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowSwatches.forEach { swatch ->
                                        val isChosen = swatch.toArgb() == activeSlotColor.toArgb()
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(swatch)
                                                .border(
                                                    BorderStroke(
                                                        width = if (isChosen) 2.5.dp else 1.dp,
                                                        color = if (isChosen) activeTheme.accent else activeTheme.borderSubtle
                                                    ),
                                                    CircleShape
                                                )
                                                .clickable {
                                                    playUiClick()
                                                    updateActiveSlot(swatch)
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isChosen) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = AutoDeckThemeEngine.bestOnColor(swatch),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Contrast safety helper
                        if (hasLowContrastWarning) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(activeTheme.warningAmber.copy(alpha = 0.14f))
                                    .border(1.dp, activeTheme.warningAmber.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = activeTheme.warningAmber,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = stringResource(R.string.theme_custom_contrast_warning),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = activeTheme.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    onClick = {
                                        playUiClick()
                                        draft = AutoDeckThemeEngine.autoFixCustomContrast(draft)
                                    },
                                    border = BorderStroke(1.dp, activeTheme.warningAmber),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = activeTheme.textPrimary),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(stringResource(R.string.theme_custom_autofix))
                                }
                            }
                        }
                    }

                    // Right: Live Mini Preview of Home + Notification Panel
                    Column(
                        modifier = Modifier
                            .weight(0.85f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.theme_live_preview_label),
                            style = MaterialTheme.typography.titleMedium,
                            color = activeTheme.textPrimary
                        )
                        LiveThemeMiniPreview(
                            palette = previewPalette,
                            showNotificationPreview = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                    }
                }

                // Footer Cancel / Apply
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            playUiClick()
                            onCancel()
                        },
                        border = BorderStroke(1.dp, activeTheme.borderSubtle),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = activeTheme.textPrimary),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("custom_theme_cancel_button")
                    ) {
                        Text(stringResource(R.string.theme_action_cancel))
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Button(
                        onClick = {
                            playUiClick()
                            onApply(draft)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = activeTheme.accent,
                            contentColor = activeTheme.onAccent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("custom_theme_apply_button")
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.theme_action_apply))
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorChannelSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    displayValue: String,
    accentColor: Color,
    onValueChange: (Float) -> Unit
) {
    val activeTheme = LocalAutoDeckTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.bodySmall, color = activeTheme.textSecondary)
            Text(
                text = displayValue,
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = activeTheme.textPrimary
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = activeTheme.textPrimary,
                activeTrackColor = accentColor,
                inactiveTrackColor = activeTheme.sliderTrackBg
            ),
            modifier = Modifier.height(28.dp)
        )
    }
}

/**
 * Reusable live miniature preview of the AutoDeck home layout (and optional notification panel)
 * rendered using any candidate [AutoDeckPalette].
 */
@Composable
fun LiveThemeMiniPreview(
    palette: AutoDeckPalette,
    showNotificationPreview: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .border(1.dp, palette.borderSubtle, RoundedCornerShape(16.dp))
    ) {
        com.example.ui.theme.ThemeDecorativeBackground(
            palette = palette,
            intensity = 1.0f
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Mini Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "10:42",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary
                )
                Text(
                    text = "Sun, 06/12",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(3) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(palette.iconPrimary.copy(alpha = 0.85f))
                        )
                    }
                }
            }

            // Mini 4 horizontal cards matching AutoDeck home proportions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Music card
                Column(
                    modifier = Modifier
                        .weight(0.39f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Brush.verticalGradient(listOf(palette.panelTop, palette.panelBottom)))
                        .border(1.dp, palette.borderSubtle, RoundedCornerShape(10.dp))
                        .padding(8.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Music",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(palette.sliderTrackBg)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.55f)
                                .fillMaxHeight()
                                .background(palette.accent)
                        )
                    }
                }

                // 3 Shortcut cards
                listOf("Auto", "Radio", "Phone").forEach { label ->
                    Box(
                        modifier = Modifier
                            .weight(0.20f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Brush.verticalGradient(listOf(palette.panelTop, palette.panelBottom)))
                            .border(1.dp, palette.borderSubtle, RoundedCornerShape(10.dp))
                            .padding(4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(palette.iconPrimary.copy(alpha = 0.22f))
                                    .border(1.dp, palette.accent.copy(alpha = 0.65f), CircleShape)
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (showNotificationPreview) {
                // Mini Notification Panel Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.notificationPanelBg)
                        .border(1.dp, palette.accent.copy(alpha = 0.42f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Notifications,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Notification Panel",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.notificationTextPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = "Clean automotive preview",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = palette.notificationTextSecondary,
                            maxLines = 1
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(palette.buttonSurface)
                            .border(1.dp, palette.borderSubtle, RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "Clear",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = palette.onButtonSurface
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            // Mini bottom bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(palette.buttonSurface)
                        .border(1.dp, palette.accent.copy(alpha = 0.5f), CircleShape)
                )
                Text(
                    text = "New Thinking. New Possibilities.",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = palette.textPrimary.copy(alpha = 0.90f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(palette.accent)
                )
            }
        }
    }
}
