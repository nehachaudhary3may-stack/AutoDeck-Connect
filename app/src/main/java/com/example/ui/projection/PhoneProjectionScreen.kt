package com.example.ui.projection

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
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.connectivity.ConnectivityTransportSummary
import com.example.system.LocalUiSoundFeedback
import com.example.ui.theme.LocalAutoDeckTheme

@Composable
fun PhoneProjectionScreen(
    summary: ConnectivityTransportSummary,
    onBack: () -> Unit,
    onOpenAndroidAuto: () -> Unit,
    onOpenAppleCarPlay: () -> Unit,
    onOpenConnectivitySettings: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .padding(horizontal = 24.dp, vertical = 18.dp)
            .testTag("phone_projection_screen"),
        verticalArrangement = Arrangement.spacedBy(18.dp)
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
                modifier = Modifier.testTag("projection_back_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                    contentDescription = "Back",
                    tint = palette.iconPrimary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Phone Projection",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
                Text(
                    text = "Genuine Android Auto & Apple CarPlay availability and launch",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenConnectivitySettings()
                },
                border = BorderStroke(1.dp, palette.dividerMuted),
                modifier = Modifier.testTag("projection_open_connectivity_button")
            ) {
                Icon(AutoDeckKiaNavGlyphs.settings(), contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Connectivity", color = palette.textPrimary)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            val aaStatus = when {
                summary.androidAutoActiveSession -> "Connected"
                summary.androidAutoInstalled -> "Available • Disconnected"
                else -> "App not installed"
            }
            val cpStatus = when {
                summary.appleCarPlayActiveSession -> "Connected"
                summary.appleCarPlayInstalled -> "Available • Disconnected"
                else -> "Bridge app not installed"
            }
            ProjectionSystemCard(
                icon = AutoDeckKiaVehicleMediaGlyphs.smartphone(),
                title = summary.androidAutoAppLabel?.takeIf { it.isNotBlank() } ?: "Android Auto",
                statusLabel = aaStatus,
                isConnected = summary.androidAutoActiveSession,
                buttonLabel = if (summary.androidAutoInstalled) "Launch Android Auto" else "Open Android Auto Slot",
                onLaunch = {
                    playUiClick()
                    onOpenAndroidAuto()
                },
                testTag = "projection_launch_android_auto",
                modifier = Modifier.weight(1f)
            )
            ProjectionSystemCard(
                icon = AutoDeckKiaVehicleMediaGlyphs.projection(),
                title = summary.appleCarPlayAppLabel?.takeIf { it.isNotBlank() } ?: "Apple CarPlay",
                statusLabel = cpStatus,
                isConnected = summary.appleCarPlayActiveSession,
                buttonLabel = if (summary.appleCarPlayInstalled) "Launch Apple CarPlay" else "Open CarPlay Slot",
                onLaunch = {
                    playUiClick()
                    onOpenAppleCarPlay()
                },
                testTag = "projection_launch_apple_carplay",
                modifier = Modifier.weight(1f)
            )
        }

        Surface(
            color = palette.panelMid,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, palette.borderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "AutoDeck reports genuine connection status from the head unit and companion projection apps. Connect your smartphone via USB cable or paired wireless adapter to start projection.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}

@Composable
private fun ProjectionSystemCard(
    icon: ImageVector,
    title: String,
    statusLabel: String,
    isConnected: Boolean,
    buttonLabel: String,
    onLaunch: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        color = palette.panelMid,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(
            width = if (isConnected) 1.5.dp else 1.dp,
            color = if (isConnected) palette.statusGreen else palette.borderSubtle
        ),
        shadowElevation = if (palette.isLightTheme) 3.dp else 0.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (isConnected) palette.statusGreen else palette.iconPrimary,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )
            Surface(
                color = if (isConnected) palette.statusGreen.copy(alpha = 0.16f) else palette.panelElevated,
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(
                    text = statusLabel.ifBlank { "Disconnected" },
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isConnected) palette.statusGreen else palette.textSecondary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onLaunch,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag(testTag)
            ) {
                Text(buttonLabel)
            }
        }
    }
}
