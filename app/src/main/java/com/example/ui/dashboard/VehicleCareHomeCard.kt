package com.example.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.VehicleCareHealthCalculator
import com.example.data.VehicleCareOverallStatus
import com.example.data.VehicleCareSummary
import com.example.data.VehicleProfile
import com.example.ui.components.OemPanelCard
import com.example.ui.theme.LocalAutoDeckTheme

@Composable
fun VehicleCareHomeCard(
    vehicleProfile: VehicleProfile,
    isCompactHeight: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val summary = remember(vehicleProfile) {
        VehicleCareHealthCalculator.computeLocalSummary(vehicleProfile)
    }

    val (statusLabelRes, statusColor) = when (summary.overallStatus) {
        VehicleCareOverallStatus.HEALTHY -> R.string.vehicle_care_status_healthy to palette.statusGreen
        VehicleCareOverallStatus.EXPIRING_SOON -> R.string.vehicle_care_status_expiring_soon to palette.warningAmber
        VehicleCareOverallStatus.EXPIRED -> R.string.vehicle_care_status_expired to palette.errorCoral
        VehicleCareOverallStatus.NO_DATES -> R.string.vehicle_care_status_no_dates to palette.textSecondary
        VehicleCareOverallStatus.UNCONFIGURED -> R.string.vehicle_care_status_unconfigured to palette.warningAmber
    }

    OemPanelCard(
        cornerRadius = 18.dp,
        onClick = onClick,
        modifier = modifier
            .fillMaxSize()
            .testTag("vehicle_care_home_card")
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(if (isCompactHeight) 14.dp else 20.dp)
        ) {
            val useHorizontalLayout = maxWidth >= 600.dp

            if (useHorizontalLayout) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left Showcase: Vehicle Image + Name + Model
                    VehicleHeroPane(
                        summary = summary,
                        isCompactHeight = isCompactHeight,
                        modifier = Modifier
                            .weight(0.46f)
                            .fillMaxHeight()
                    )

                    // Right Telemetry: Overall Status, Attention Count, Upcoming Expiry, Open CTA
                    VehicleCareMetricsPane(
                        summary = summary,
                        statusLabel = stringResource(statusLabelRes),
                        statusColor = statusColor,
                        isCompactHeight = isCompactHeight,
                        modifier = Modifier
                            .weight(0.54f)
                            .fillMaxHeight()
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    VehicleHeroPane(
                        summary = summary,
                        isCompactHeight = true,
                        modifier = Modifier
                            .weight(0.48f)
                            .fillMaxWidth()
                    )
                    VehicleCareMetricsPane(
                        summary = summary,
                        statusLabel = stringResource(statusLabelRes),
                        statusColor = statusColor,
                        isCompactHeight = true,
                        modifier = Modifier
                            .weight(0.52f)
                            .fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun VehicleHeroPane(
    summary: VehicleCareSummary,
    isCompactHeight: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val heroShape = RoundedCornerShape(14.dp)

    Box(
        modifier = modifier
            .clip(heroShape)
            .background(palette.panelElevated.copy(alpha = 0.58f), heroShape)
            .border(BorderStroke(1.dp, palette.borderSubtle), heroShape)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_vehicle_creta),
            contentDescription = stringResource(R.string.cd_vehicle_care_image),
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .clip(heroShape)
                .testTag("vehicle_care_card_image")
        )

        // Dark-tinted gradient scrim for crisp OEM text legibility across all themes
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.45f),
                        0.42f to Color.Black.copy(alpha = 0.12f),
                        1.0f to Color.Black.copy(alpha = 0.84f)
                    )
                )
        )

        // Top badge: Vehicle Care pill + registration plate if available
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopStart)
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val badgeShape = RoundedCornerShape(8.dp)
            Row(
                modifier = Modifier
                    .clip(badgeShape)
                    .background(palette.accentContainer.copy(alpha = 0.90f), badgeShape)
                    .border(BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)), badgeShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.car(),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = stringResource(R.string.vehicle_care_badge_title),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary
                )
            }

            if (summary.registrationBadge.isNotBlank()) {
                val regShape = RoundedCornerShape(8.dp)
                Box(
                    modifier = Modifier
                        .clip(regShape)
                        .background(Color.Black.copy(alpha = 0.58f), regShape)
                        .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)), regShape)
                ) {
                    Text(
                        text = summary.registrationBadge,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Bottom overlay: Vehicle Name & Vehicle Model
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomStart)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = summary.vehicleName,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = if (isCompactHeight) 20.sp else 24.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("vehicle_care_card_name")
            )
            Text(
                text = "${stringResource(R.string.vehicle_care_model_prefix)}: ${summary.vehicleModel}",
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Medium
                ),
                color = Color.White.copy(alpha = 0.88f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("vehicle_care_card_model")
            )
        }
    }
}

@Composable
private fun VehicleCareMetricsPane(
    summary: VehicleCareSummary,
    statusLabel: String,
    statusColor: Color,
    isCompactHeight: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val attentionText = when (summary.attentionCount) {
        0 -> stringResource(R.string.vehicle_care_attention_count_zero)
        1 -> stringResource(R.string.vehicle_care_attention_count_one)
        else -> stringResource(R.string.vehicle_care_attention_count_many, summary.attentionCount)
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // 1. Overall Document Status Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.vehicle_care_overall_status_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                val statusShape = RoundedCornerShape(10.dp)
                Row(
                    modifier = Modifier
                        .clip(statusShape)
                        .background(statusColor.copy(alpha = 0.16f), statusShape)
                        .border(BorderStroke(1.dp, statusColor.copy(alpha = 0.55f)), statusShape)
                        .testTag("vehicle_care_card_overall_status")
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = when (summary.overallStatus) {
                            VehicleCareOverallStatus.HEALTHY -> AutoDeckKiaNavGlyphs.checkCircle(filled = true)
                            VehicleCareOverallStatus.EXPIRED,
                            VehicleCareOverallStatus.EXPIRING_SOON -> AutoDeckKiaNavGlyphs.warning()
                            else -> AutoDeckKiaNavGlyphs.shield(filled = true)
                        },
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = statusColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // 2. Number of documents requiring attention
            val attentionShape = RoundedCornerShape(12.dp)
            Column(
                modifier = Modifier
                    .clip(attentionShape)
                    .background(
                        if (summary.attentionCount > 0) {
                            palette.warningAmber.copy(alpha = 0.14f)
                        } else {
                            palette.panelElevated.copy(alpha = 0.65f)
                        },
                        attentionShape
                    )
                    .border(
                        BorderStroke(
                            1.dp,
                            if (summary.attentionCount > 0) {
                                palette.warningAmber.copy(alpha = 0.55f)
                            } else {
                                palette.borderSubtle
                            }
                        ),
                        attentionShape
                    )
                    .testTag("vehicle_care_card_attention_box")
                    .padding(horizontal = 14.dp, vertical = if (isCompactHeight) 8.dp else 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = summary.attentionCount.toString(),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (summary.attentionCount > 0) palette.warningAmber else palette.statusGreen,
                    modifier = Modifier.testTag("vehicle_care_card_attention_count")
                )
                Text(
                    text = attentionText,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // 3. Most Important Upcoming Expiry
        val upcomingShape = RoundedCornerShape(14.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(upcomingShape)
                .background(palette.panelElevated.copy(alpha = 0.58f), upcomingShape)
                .border(BorderStroke(1.dp, palette.borderSubtle), upcomingShape)
                .testTag("vehicle_care_card_upcoming_expiry")
                .padding(horizontal = 14.dp, vertical = if (isCompactHeight) 10.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val upcoming = summary.mostImportantUpcomingExpiry
            Icon(
                imageVector = if (upcoming != null) AutoDeckKiaVehicleMediaGlyphs.clock() else AutoDeckKiaNavGlyphs.calendar(),
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(24.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.vehicle_care_upcoming_expiry_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textSecondary
                )
                if (upcoming != null) {
                    Text(
                        text = "${upcoming.title} • ${upcoming.expiryDate}",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Text(
                        text = stringResource(R.string.vehicle_care_no_upcoming_expiry),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (upcoming != null) {
                val deltaColor = when {
                    (upcoming.daysRemaining ?: 0L) < 0L -> palette.errorCoral
                    (upcoming.daysRemaining ?: 0L) <= 30L -> palette.warningAmber
                    else -> palette.statusGreen
                }
                val deltaShape = RoundedCornerShape(8.dp)
                Box(
                    modifier = Modifier
                        .clip(deltaShape)
                        .background(deltaColor.copy(alpha = 0.16f), deltaShape)
                        .border(BorderStroke(1.dp, deltaColor.copy(alpha = 0.5f)), deltaShape)
                ) {
                    Text(
                        text = VehicleCareHealthCalculator.formatDaysDeltaLabel(upcoming.daysRemaining),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = deltaColor,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // 4. Footer CTA: Tap to open full Vehicle Care module
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.vehicle_care_attention_label) + ": $attentionText",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(R.string.vehicle_care_open_cta),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.accent
                )
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.chevronRight(),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
