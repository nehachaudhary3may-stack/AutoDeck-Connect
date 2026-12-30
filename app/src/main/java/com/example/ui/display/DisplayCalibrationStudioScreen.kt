package com.example.ui.display

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.R
import com.example.display.DisplayCalibrationConfig
import com.example.display.DisplayCalibrationEngine
import com.example.display.DisplayCalibrationModeBehavior
import com.example.display.DisplayCalibrationProfile
import com.example.display.DisplayDensityPreset
import com.example.display.DisplayHardwareInfo
import com.example.display.DisplayProfileSlot
import com.example.system.BrightnessUiState
import com.example.system.LocalUiSoundFeedback
import com.example.system.SystemQuickControlHelper
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.theme.AutoDeckThemeEngine
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun DisplayCalibrationStudioRoute(
    config: DisplayCalibrationConfig,
    isCurrentThemeLight: Boolean,
    onConfigChange: (DisplayCalibrationConfig) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val hardwareInfo = remember(context) { DisplayCalibrationEngine.readDisplayHardwareInfo(context) }
    var brightnessState by remember { mutableStateOf(SystemQuickControlHelper.readBrightnessState(context)) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        brightnessState = SystemQuickControlHelper.readBrightnessState(context)
    }

    DisplayCalibrationStudioScreenContent(
        config = config,
        isCurrentThemeLight = isCurrentThemeLight,
        hardwareInfo = hardwareInfo,
        brightnessState = brightnessState,
        onConfigChange = onConfigChange,
        onApplyBrightness = { percent ->
            brightnessState = SystemQuickControlHelper.applyBrightnessPercent(context, activity, percent)
        },
        onRequestWriteSettings = {
            SystemQuickControlHelper.openWriteSettingsPermission(context)
        },
        onOpenAndroidDisplaySettings = {
            SystemQuickControlHelper.openDisplaySettings(context)
        },
        onBack = onBack,
        modifier = modifier
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DisplayCalibrationStudioScreenContent(
    config: DisplayCalibrationConfig,
    isCurrentThemeLight: Boolean,
    hardwareInfo: DisplayHardwareInfo,
    brightnessState: BrightnessUiState,
    onConfigChange: (DisplayCalibrationConfig) -> Unit,
    onApplyBrightness: (Int) -> Unit,
    onRequestWriteSettings: () -> Unit,
    onOpenAndroidDisplaySettings: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    var editingSlot by remember { mutableStateOf(config.resolveActiveSlot(isCurrentThemeLight)) }
    val activeProfile = config.profileFor(editingSlot)

    // Pick a representative Day/Night base palette for the preview card
    val previewBasePalette = remember(palette, editingSlot) {
        if (editingSlot == DisplayProfileSlot.DAY && !palette.isLightTheme) {
            AutoDeckThemeEngine.resolvePalette(com.example.ui.theme.AutoDeckThemeId.BEIGE)
        } else if (editingSlot == DisplayProfileSlot.NIGHT && palette.isLightTheme) {
            AutoDeckThemeEngine.resolvePalette(com.example.ui.theme.AutoDeckThemeId.ORIGINAL_PURPLE)
        } else {
            palette
        }
    }

    BackHandler { onBack() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom))
            )
            .testTag("display_calibration_studio_screen")
    ) {
        ThemeDecorativeBackground(palette = palette)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                .navigationBarsPadding()
        ) {
            // OEM Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = { playUiClick(); onBack() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("display_cal_back_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                        contentDescription = stringResource(R.string.cd_back),
                        tint = palette.textPrimary
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.display_cal_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.display_cal_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = {
                        playUiClick()
                        val defaultForSlot = if (editingSlot == DisplayProfileSlot.DAY) {
                            DisplayCalibrationProfile.DEFAULT_DAY
                        } else {
                            DisplayCalibrationProfile.DEFAULT_NIGHT
                        }
                        onConfigChange(config.updateSlot(editingSlot, defaultForSlot))
                        onApplyBrightness(defaultForSlot.brightnessPercent)
                    },
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("display_cal_restore_default_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.restore(),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.display_cal_restore_defaults), maxLines = 1)
                }
            }
            OemHorizontalAccentDivider()

            val leftPane: @Composable () -> Unit = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    DisplayCalibrationPreviewCard(
                        basePalette = previewBasePalette,
                        previewProfile = activeProfile,
                        editingSlot = editingSlot,
                        hardwareInfo = hardwareInfo
                    )

                    // Honest Hardware Limits & Android Display Settings Shortcut Card
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = palette.panelMid,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("display_cal_honesty_notice")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaNavGlyphs.shield(filled = true),
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.display_cal_honesty_notice),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary
                                )
                            }

                            OutlinedButton(
                                onClick = { playUiClick(); onOpenAndroidDisplaySettings() },
                                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("display_cal_open_android_display_settings")
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaNavGlyphs.settings(filled = false),
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.display_cal_android_settings_cta))
                            }
                        }
                    }
                }
            }

            val rightPane: @Composable () -> Unit = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Enable + Day/Night Selection Card
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = palette.panelMid,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.display_cal_enable_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = stringResource(R.string.display_cal_enable_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textSecondary
                                    )
                                }
                                Switch(
                                    checked = config.calibrationEnabled,
                                    onCheckedChange = { enabled ->
                                        playUiClick()
                                        onConfigChange(config.copy(calibrationEnabled = enabled))
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = palette.onAccent,
                                        checkedTrackColor = palette.accent
                                    ),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("display_cal_enable_toggle")
                                )
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                DisplayProfileSlot.entries.forEach { slot ->
                                    val selected = editingSlot == slot
                                    FilterChip(
                                        selected = selected,
                                        onClick = { playUiClick(); editingSlot = slot },
                                        label = { Text("${slot.label} Profile") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = palette.accentContainer,
                                            selectedLabelColor = palette.textPrimary
                                        ),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("display_cal_slot_${slot.key}")
                                    )
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                DisplayCalibrationModeBehavior.entries.forEach { behavior ->
                                    val selected = config.modeBehavior == behavior
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            playUiClick()
                                            onConfigChange(config.copy(modeBehavior = behavior))
                                        },
                                        label = { Text(behavior.label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = palette.accentContainer,
                                            selectedLabelColor = palette.textPrimary
                                        ),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("display_cal_behavior_${behavior.key}")
                                    )
                                }
                            }
                        }
                    }

                    // Brightness Card
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = palette.panelMid,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CalibrationSliderRow(
                                title = stringResource(R.string.display_cal_brightness_title),
                                valueLabel = "${activeProfile.brightnessPercent}%",
                                value = activeProfile.brightnessPercent.toFloat(),
                                valueRange = DisplayCalibrationProfile.MIN_BRIGHTNESS_PERCENT.toFloat()..DisplayCalibrationProfile.MAX_BRIGHTNESS_PERCENT.toFloat(),
                                onValueChange = { raw ->
                                    val pct = raw.roundToInt().coerceIn(5, 100)
                                    onConfigChange(config.updateSlot(editingSlot, activeProfile.copy(brightnessPercent = pct)))
                                    onApplyBrightness(pct)
                                },
                                testTag = "display_cal_brightness_slider"
                            )
                            Text(
                                text = if (brightnessState.canWriteSystemSettings) {
                                    stringResource(R.string.display_cal_brightness_system_ok)
                                } else {
                                    stringResource(R.string.display_cal_brightness_window_only)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                            if (!brightnessState.canWriteSystemSettings) {
                                OutlinedButton(
                                    onClick = { playUiClick(); onRequestWriteSettings() },
                                    border = BorderStroke(1.dp, palette.borderSubtle),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("display_cal_grant_write_settings_button")
                                ) {
                                    Text(stringResource(R.string.display_cal_grant_write_settings))
                                }
                            }
                        }
                    }

                    // Contrast & Colour Appearance Card
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = palette.panelMid,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.display_cal_colour_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary
                            )
                            CalibrationSliderRow(
                                title = stringResource(R.string.display_cal_contrast_title),
                                valueLabel = String.format(Locale.US, "%.2fx", activeProfile.contrastMultiplier),
                                value = activeProfile.contrastMultiplier,
                                valueRange = DisplayCalibrationProfile.MIN_CONTRAST..DisplayCalibrationProfile.MAX_CONTRAST,
                                onValueChange = { raw ->
                                    val snapped = (raw * 20f).roundToInt() / 20f
                                    onConfigChange(config.updateSlot(editingSlot, activeProfile.copy(contrastMultiplier = snapped)))
                                },
                                testTag = "display_cal_contrast_slider"
                            )
                            CalibrationSliderRow(
                                title = stringResource(R.string.display_cal_warmth_title),
                                valueLabel = when {
                                    activeProfile.warmthShift > 0.05f -> "Warm +${(activeProfile.warmthShift * 100).roundToInt()}"
                                    activeProfile.warmthShift < -0.05f -> "Cool ${(activeProfile.warmthShift * 100).roundToInt()}"
                                    else -> "Neutral"
                                },
                                value = activeProfile.warmthShift,
                                valueRange = DisplayCalibrationProfile.MIN_WARMTH..DisplayCalibrationProfile.MAX_WARMTH,
                                onValueChange = { raw ->
                                    val snapped = (raw * 20f).roundToInt() / 20f
                                    onConfigChange(config.updateSlot(editingSlot, activeProfile.copy(warmthShift = snapped)))
                                },
                                testTag = "display_cal_warmth_slider"
                            )
                            CalibrationSliderRow(
                                title = stringResource(R.string.display_cal_saturation_title),
                                valueLabel = "${(activeProfile.saturationMultiplier * 100).roundToInt()}%",
                                value = activeProfile.saturationMultiplier,
                                valueRange = DisplayCalibrationProfile.MIN_SATURATION..DisplayCalibrationProfile.MAX_SATURATION,
                                onValueChange = { raw ->
                                    val snapped = (raw * 20f).roundToInt() / 20f
                                    onConfigChange(config.updateSlot(editingSlot, activeProfile.copy(saturationMultiplier = snapped)))
                                },
                                testTag = "display_cal_saturation_slider"
                            )
                            CalibrationSliderRow(
                                title = stringResource(R.string.display_cal_soft_dim_title),
                                valueLabel = "${activeProfile.softDimPercent}%",
                                value = activeProfile.softDimPercent.toFloat(),
                                valueRange = DisplayCalibrationProfile.MIN_SOFT_DIM_PERCENT.toFloat()..DisplayCalibrationProfile.MAX_SOFT_DIM_PERCENT.toFloat(),
                                onValueChange = { raw ->
                                    onConfigChange(config.updateSlot(editingSlot, activeProfile.copy(softDimPercent = raw.roundToInt())))
                                },
                                testTag = "display_cal_soft_dim_slider"
                            )
                        }
                    }

                    // Density Presets, UI Scale & Text Size Card
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = palette.panelMid,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.display_cal_scale_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                DisplayDensityPreset.entries.forEach { preset ->
                                    val selected = activeProfile.densityPreset == preset
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            playUiClick()
                                            onConfigChange(
                                                config.updateSlot(
                                                    editingSlot,
                                                    activeProfile.copy(
                                                        densityPreset = preset,
                                                        uiScale = preset.uiScale,
                                                        textScale = preset.textScale
                                                    )
                                                )
                                            )
                                        },
                                        label = { Text(preset.label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = palette.accentContainer,
                                            selectedLabelColor = palette.textPrimary
                                        ),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("display_cal_density_${preset.key}")
                                    )
                                }
                            }
                            Text(
                                text = activeProfile.densityPreset.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )

                            CalibrationSliderRow(
                                title = stringResource(R.string.display_cal_ui_scale_title),
                                valueLabel = "${(activeProfile.uiScale * 100).roundToInt()}%",
                                value = activeProfile.uiScale,
                                valueRange = DisplayCalibrationProfile.MIN_UI_SCALE..DisplayCalibrationProfile.MAX_UI_SCALE,
                                onValueChange = { raw ->
                                    val snapped = (raw * 50f).roundToInt() / 50f
                                    onConfigChange(config.updateSlot(editingSlot, activeProfile.copy(uiScale = snapped)))
                                },
                                testTag = "display_cal_ui_scale_slider"
                            )
                            CalibrationSliderRow(
                                title = stringResource(R.string.display_cal_text_size_title),
                                valueLabel = "${(activeProfile.textScale * 100).roundToInt()}%",
                                value = activeProfile.textScale,
                                valueRange = DisplayCalibrationProfile.MIN_TEXT_SCALE..DisplayCalibrationProfile.MAX_TEXT_SCALE,
                                onValueChange = { raw ->
                                    val snapped = (raw * 20f).roundToInt() / 20f
                                    onConfigChange(config.updateSlot(editingSlot, activeProfile.copy(textScale = snapped)))
                                },
                                testTag = "display_cal_text_size_slider"
                            )
                        }
                    }
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                if (maxWidth >= 780.dp) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(0.44f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                        ) { leftPane() }
                        Column(
                            modifier = Modifier
                                .weight(0.56f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                        ) { rightPane() }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item(key = "preview") { leftPane() }
                        item(key = "controls") { rightPane() }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalibrationSliderRow(
    title: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    testTag: String
) {
    val palette = LocalAutoDeckTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = palette.textPrimary
            )
            Text(
                text = valueLabel,
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color = palette.accent,
                modifier = Modifier.testTag("${testTag}_value")
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = palette.accent,
                activeTrackColor = palette.accent,
                inactiveTrackColor = palette.sliderTrackBg
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
    }
}
