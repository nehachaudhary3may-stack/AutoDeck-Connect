package com.example.ui.climate

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.system.LocalUiSoundFeedback
import com.example.ui.theme.LocalAutoDeckTheme

/**
 * Probes genuine Android Automotive Car HVAC feature availability.
 * Standard aftermarket Android 10.1" head units do not expose CarProperty HVAC APIs.
 */
object ClimateHardwareProbe {
    fun hasAutomotiveHvacFeature(context: Context): Boolean {
        val pm = context.packageManager
        return pm.hasSystemFeature(PackageManager.FEATURE_AUTOMOTIVE) &&
            pm.hasSystemFeature("android.hardware.type.automotive")
    }
}

@Composable
fun ClimateCentreScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val isHardwareSupported = remember(context) {
        ClimateHardwareProbe.hasAutomotiveHvacFeature(context)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .padding(horizontal = 24.dp, vertical = 18.dp)
            .verticalScroll(rememberScrollState())
            .testTag("climate_centre_screen"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IconButton(
                onClick = {
                    playUiClick()
                    onBack()
                },
                modifier = Modifier.testTag("climate_back_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                    contentDescription = "Back",
                    tint = palette.iconPrimary
                )
            }
            Column {
                Text(
                    text = "Climate",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
                Text(
                    text = "Cabin climate status & supported head-unit controls",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }

        // Honest Hardware Availability Banner
        Surface(
            color = palette.panelMid,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, palette.warningAmber.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.info(),
                    contentDescription = "Hardware status",
                    tint = palette.warningAmber,
                    modifier = Modifier.size(28.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isHardwareSupported) {
                            "Vehicle HVAC bridge detected (read-only)"
                        } else {
                            "Climate Hardware Not Connected"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "This Android head unit does not expose CAN-bus or factory HVAC sensors/controls to third-party launchers. Use your vehicle's physical climate panel to adjust temperature, fan speed, A/C, and defrost.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }
            }
        }

        // Unsupported Control Matrix (clearly marked — no fake sliders or fabricated temperatures)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ClimateStatusTile(
                icon = AutoDeckKiaVehicleMediaGlyphs.thermometer(),
                title = "Cabin Temperature",
                status = "Not connected",
                detail = "No live cabin sensor feed",
                modifier = Modifier.weight(1f)
            )
            ClimateStatusTile(
                icon = AutoDeckKiaVehicleMediaGlyphs.wind(),
                title = "Fan Speed",
                status = "Hardware unsupported",
                detail = "Physical dial required",
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ClimateStatusTile(
                icon = AutoDeckKiaVehicleMediaGlyphs.climate(),
                title = "A/C Compressor",
                status = "Hardware unsupported",
                detail = "Physical button required",
                modifier = Modifier.weight(1f)
            )
            ClimateStatusTile(
                icon = AutoDeckKiaVehicleMediaGlyphs.airRecirculate(),
                title = "Recirculation / Defrost",
                status = "Hardware unsupported",
                detail = "Physical button required",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ClimateStatusTile(
    icon: ImageVector,
    title: String,
    status: String,
    detail: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        color = palette.panelMid,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, palette.borderSubtle),
        shadowElevation = if (palette.isLightTheme) 2.dp else 0.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = palette.iconSubtle,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
            }
            Text(
                text = "—",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Medium),
                color = palette.textSecondary
            )
            Text(
                text = status,
                style = MaterialTheme.typography.labelLarge,
                color = palette.warningAmber
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
    }
}
