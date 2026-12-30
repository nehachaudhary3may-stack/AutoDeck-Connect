package com.example.ui.display

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.display.DisplayCalibrationEngine
import com.example.display.DisplayCalibrationProfile
import com.example.display.DisplayHardwareInfo
import com.example.display.DisplayProfileSlot
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.AutoDeckPalette
import java.util.Locale

@Composable
internal fun DisplayCalibrationPreviewCard(
    basePalette: AutoDeckPalette,
    previewProfile: DisplayCalibrationProfile,
    editingSlot: DisplayProfileSlot,
    hardwareInfo: DisplayHardwareInfo,
    modifier: Modifier = Modifier
) {
    val calibratedPalette = remember(basePalette, previewProfile) {
        DisplayCalibrationEngine.calibratePalette(basePalette, previewProfile)
    }
    val contrastRatio = remember(calibratedPalette) {
        DisplayCalibrationEngine.computeContrastRatio(
            calibratedPalette.textPrimary,
            calibratedPalette.panelMid
        )
    }
    val readabilityText = DisplayCalibrationEngine.readabilityLabel(contrastRatio)
    val baseDensity = LocalDensity.current
    val previewDensity = remember(baseDensity, previewProfile.uiScale, previewProfile.textScale) {
        Density(
            density = baseDensity.density * previewProfile.uiScale.coerceIn(0.90f, 1.16f),
            fontScale = baseDensity.fontScale * previewProfile.textScale.coerceIn(0.85f, 1.30f)
        )
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = basePalette.panelMid,
        border = BorderStroke(1.dp, basePalette.borderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .testTag("display_cal_live_preview_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.display_cal_preview_title, editingSlot.label),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = basePalette.textPrimary
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = basePalette.accentContainer,
                    border = BorderStroke(1.dp, basePalette.accent.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = String.format(Locale.US, "%.1f:1 • %s", contrastRatio, readabilityText),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = basePalette.accent,
                        modifier = Modifier
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("display_cal_contrast_ratio_badge")
                    )
                }
            }

            // Live mini dashboard rendered using calibrated palette + scaled density
            Surface(
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, calibratedPalette.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(calibratedPalette.backgroundTop, calibratedPalette.backgroundBottom)
                            )
                        )
                        .padding(12.dp)
                ) {
                    CompositionLocalProvider(LocalDensity provides previewDensity) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "09:41",
                                        style = MaterialTheme.typography.headlineSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = calibratedPalette.textPrimary
                                    )
                                    Text(
                                        text = "Hyundai Creta • ${editingSlot.label} Mode",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = calibratedPalette.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = calibratedPalette.accentContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = AutoDeckKiaNavGlyphs.checkCircle(filled = true),
                                            contentDescription = null,
                                            tint = calibratedPalette.accent,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "Readable",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = calibratedPalette.textPrimary
                                        )
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = calibratedPalette.panelMid,
                                border = BorderStroke(1.dp, calibratedPalette.borderSubtle),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = AutoDeckKiaVehicleMediaGlyphs.musicNote(filled = true),
                                            contentDescription = null,
                                            tint = calibratedPalette.accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Highway Cruising Mix",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = calibratedPalette.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "Sample card • Clear contrast check",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = calibratedPalette.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    LinearProgressIndicator(
                                        progress = { 0.62f },
                                        color = calibratedPalette.accent,
                                        trackColor = calibratedPalette.sliderTrackBg,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(5.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {},
                                    enabled = true,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = calibratedPalette.accent,
                                        contentColor = calibratedPalette.onAccent
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Primary", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = {},
                                    border = BorderStroke(1.dp, calibratedPalette.borderSubtle),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = calibratedPalette.buttonSurface,
                                        contentColor = calibratedPalette.onButtonSurface
                                    ),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Secondary", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }

            // Original Resolution Preserved readout
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = basePalette.panelElevated.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, basePalette.borderSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("display_cal_resolution_info")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.info(filled = true),
                        contentDescription = null,
                        tint = basePalette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(
                            R.string.display_cal_resolution_preserved_fmt,
                            hardwareInfo.resolutionLabel,
                            hardwareInfo.densityDpi,
                            hardwareInfo.refreshRateHz.toInt()
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = basePalette.textSecondary
                    )
                }
            }
        }
    }
}
