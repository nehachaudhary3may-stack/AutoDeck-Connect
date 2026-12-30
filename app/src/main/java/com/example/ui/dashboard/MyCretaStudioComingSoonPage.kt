package com.example.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.data.VehicleProfile
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemPanelCard
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import java.text.NumberFormat
import java.util.Locale

/**
 * Rendering slot abstraction for My Creta Studio.
 * Currently displays the user-supplied static hero studio cutout ([StaticHeroImage]).
 * Designed so a real interactive 3D model viewer can drop in via [Interactive3DModelSlot]
 * without restructuring Page 2 or losing live vehicle profile wiring.
 */
@Immutable
sealed interface CretaStudioRenderMode {
    data class StaticHeroImage(
        val drawableResId: Int = R.drawable.creta_studio_hero,
        val preserveAspectRatio: Boolean = true
    ) : CretaStudioRenderMode

    data class Interactive3DModelSlot(
        val modelAssetUri: String,
        val isRuntimeSupported: Boolean = false
    ) : CretaStudioRenderMode
}

/**
 * Page 2 of AutoDeck 2.0: MY CRETA STUDIO.
 *
 * Renders the user-supplied white Hyundai Creta studio cutout (`R.drawable.creta_studio_hero`)
 * inside a clean obsidian showroom stage with preserved aspect ratio ([ContentScale.Fit]),
 * paired with live [VehicleProfile] details, real document health, and working navigation
 * actions to Vehicle Care, Service History, Document Vault, Edit Profile, Budget, and Mileage.
 *
 * Preserves the root `creta_studio_coming_soon_page` test tag for existing navigation test compatibility.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MyCretaStudioComingSoonPage(
    vehicleProfile: VehicleProfile = VehicleProfile(),
    isCompactHeight: Boolean = false,
    renderMode: CretaStudioRenderMode = CretaStudioRenderMode.StaticHeroImage(),
    onOpenVehicleCare: () -> Unit = {},
    onOpenServiceHistory: () -> Unit = {},
    onOpenDocuments: () -> Unit = {},
    onEditProfile: () -> Unit = {},
    onOpenBudget: () -> Unit = {},
    onOpenMileage: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    val showcase = remember(vehicleProfile) {
        VehicleCareHealthCalculator.resolveShowcaseDisplay(vehicleProfile)
    }
    val careSummary = remember(vehicleProfile) {
        VehicleCareHealthCalculator.computeLocalSummary(vehicleProfile)
    }
    val odometerText = remember(vehicleProfile.odometerKm) {
        if (vehicleProfile.odometerKm > 0) {
            "${NumberFormat.getIntegerInstance(Locale.US).format(vehicleProfile.odometerKm)} km"
        } else {
            "Not set"
        }
    }

    val healthTint = when (careSummary.overallStatus) {
        VehicleCareOverallStatus.HEALTHY -> palette.statusGreen
        VehicleCareOverallStatus.EXPIRING_SOON -> palette.warningAmber
        VehicleCareOverallStatus.EXPIRED -> palette.errorCoral
        VehicleCareOverallStatus.NO_DATES,
        VehicleCareOverallStatus.UNCONFIGURED -> palette.textSecondary
    }
    val healthLabel = when (careSummary.overallStatus) {
        VehicleCareOverallStatus.HEALTHY -> "All Docs Valid"
        VehicleCareOverallStatus.EXPIRING_SOON -> "${careSummary.expiringSoonCount} Due Soon"
        VehicleCareOverallStatus.EXPIRED -> "${careSummary.expiredCount} Expired"
        VehicleCareOverallStatus.NO_DATES -> "No Expiry Dates"
        VehicleCareOverallStatus.UNCONFIGURED -> "Profile Pending"
    }

    OemPanelCard(
        cornerRadius = 18.dp,
        modifier = modifier
            .fillMaxSize()
            .testTag("creta_studio_coming_soon_page")
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = if (isCompactHeight) 10.dp else 14.dp)
        ) {
            val useSplitLayout = maxWidth >= 680.dp

            if (useSplitLayout) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CretaStudioHeroStage(
                        renderMode = renderMode,
                        vehicleTitle = showcase.fullTitle,
                        registrationText = vehicleProfile.registrationNumber,
                        accentColor = palette.accent,
                        borderColor = palette.borderSubtle,
                        modifier = Modifier
                            .weight(1.38f)
                            .fillMaxHeight()
                    )

                    CretaStudioInfoPanel(
                        showcaseTitle = showcase.fullTitle,
                        variantSubtitle = listOf(showcase.year, showcase.colour, showcase.fuelType.label)
                            .filter { it.isNotBlank() }
                            .joinToString(" • "),
                        registrationNumber = vehicleProfile.registrationNumber,
                        rtoCity = listOf(vehicleProfile.rtoRegistrationCode, vehicleProfile.rtoRegistrationCity)
                            .filter { it.isNotBlank() }
                            .joinToString(" • "),
                        odometerText = odometerText,
                        fuelLabel = vehicleProfile.fuelType.label,
                        colourLabel = vehicleProfile.vehicleColour.ifBlank { showcase.colour },
                        healthLabel = healthLabel,
                        healthTint = healthTint,
                        isCompact = isCompactHeight,
                        enableInternalScroll = isCompactHeight,
                        onOpenVehicleCare = { playUiClick(); onOpenVehicleCare() },
                        onOpenServiceHistory = { playUiClick(); onOpenServiceHistory() },
                        onOpenDocuments = { playUiClick(); onOpenDocuments() },
                        onEditProfile = { playUiClick(); onEditProfile() },
                        onOpenBudget = { playUiClick(); onOpenBudget() },
                        onOpenMileage = { playUiClick(); onOpenMileage() },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CretaStudioHeroStage(
                        renderMode = renderMode,
                        vehicleTitle = showcase.fullTitle,
                        registrationText = vehicleProfile.registrationNumber,
                        accentColor = palette.accent,
                        borderColor = palette.borderSubtle,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (isCompactHeight) 168.dp else 220.dp)
                    )

                    CretaStudioInfoPanel(
                        showcaseTitle = showcase.fullTitle,
                        variantSubtitle = listOf(showcase.year, showcase.colour, showcase.fuelType.label)
                            .filter { it.isNotBlank() }
                            .joinToString(" • "),
                        registrationNumber = vehicleProfile.registrationNumber,
                        rtoCity = listOf(vehicleProfile.rtoRegistrationCode, vehicleProfile.rtoRegistrationCity)
                            .filter { it.isNotBlank() }
                            .joinToString(" • "),
                        odometerText = odometerText,
                        fuelLabel = vehicleProfile.fuelType.label,
                        colourLabel = vehicleProfile.vehicleColour.ifBlank { showcase.colour },
                        healthLabel = healthLabel,
                        healthTint = healthTint,
                        isCompact = isCompactHeight,
                        enableInternalScroll = false,
                        onOpenVehicleCare = { playUiClick(); onOpenVehicleCare() },
                        onOpenServiceHistory = { playUiClick(); onOpenServiceHistory() },
                        onOpenDocuments = { playUiClick(); onOpenDocuments() },
                        onEditProfile = { playUiClick(); onEditProfile() },
                        onOpenBudget = { playUiClick(); onOpenBudget() },
                        onOpenMileage = { playUiClick(); onOpenMileage() },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun CretaStudioHeroStage(
    renderMode: CretaStudioRenderMode,
    vehicleTitle: String,
    registrationText: String,
    accentColor: Color,
    borderColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val stageShape = RoundedCornerShape(16.dp)
    val studioBackdrop = Color(0xFF000000)

    Box(
        modifier = modifier
            .clip(stageShape)
            .background(studioBackdrop)
            .border(BorderStroke(1.dp, borderColor.copy(alpha = 0.65f)), stageShape)
    ) {
        // Subtle ambient rim halo behind the vehicle cutout
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.22f),
                        accentColor.copy(alpha = 0.05f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.50f, h * 0.56f),
                    radius = minOf(w, h) * 0.62f
                ),
                radius = minOf(w, h) * 0.62f,
                center = Offset(w * 0.50f, h * 0.56f)
            )
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        accentColor.copy(alpha = 0.40f),
                        Color.Transparent
                    )
                ),
                start = Offset(w * 0.12f, h * 0.88f),
                end = Offset(w * 0.88f, h * 0.88f),
                strokeWidth = 1.6f
            )
        }

        when (renderMode) {
            is CretaStudioRenderMode.StaticHeroImage -> {
                Image(
                    painter = painterResource(id = renderMode.drawableResId),
                    contentDescription = stringResource(R.string.creta_studio_hero_cd),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp, vertical = 14.dp)
                        .testTag("creta_studio_hero_image")
                )
            }
            is CretaStudioRenderMode.Interactive3DModelSlot -> {
                // Reserved slot for a future native 3D renderer; never fakes a 3D model.
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.car(filled = true),
                        contentDescription = stringResource(R.string.creta_studio_hero_cd),
                        tint = accentColor,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = vehicleTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White
                    )
                    Text(
                        text = stringResource(R.string.creta_studio_3d_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                }
            }
        }

        // Top-left live studio status pill
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.Black.copy(alpha = 0.68f))
                .border(BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)), RoundedCornerShape(50))
                .padding(horizontal = 12.dp, vertical = 5.dp)
                .testTag("creta_studio_badge_coming_soon"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accentColor)
            )
            Text(
                text = stringResource(R.string.creta_studio_badge_live),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.3.sp
                ),
                color = Color.White,
                maxLines = 1
            )
        }

        // Top-right reserved 3D slot badge (honest indicator)
        Surface(
            color = Color.Black.copy(alpha = 0.62f),
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp)
        ) {
            Text(
                text = stringResource(R.string.creta_studio_badge_3d_ready),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.80f),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                maxLines = 1
            )
        }

        // Bottom-left registration badge if configured
        if (registrationText.isNotBlank()) {
            Surface(
                color = Color.Black.copy(alpha = 0.72f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp)
                    .testTag("creta_studio_registration")
            ) {
                Text(
                    text = registrationText,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    maxLines = 1
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CretaStudioInfoPanel(
    showcaseTitle: String,
    variantSubtitle: String,
    registrationNumber: String,
    rtoCity: String,
    odometerText: String,
    fuelLabel: String,
    colourLabel: String,
    healthLabel: String,
    healthTint: Color,
    isCompact: Boolean,
    enableInternalScroll: Boolean = false,
    onOpenVehicleCare: () -> Unit,
    onOpenServiceHistory: () -> Unit,
    onOpenDocuments: () -> Unit,
    onEditProfile: () -> Unit,
    onOpenBudget: () -> Unit,
    onOpenMileage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current

    Column(
        modifier = modifier
            .then(
                if (enableInternalScroll) Modifier.verticalScroll(rememberScrollState()) else Modifier
            ),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.creta_studio_title),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp
                    ),
                    color = palette.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("creta_studio_title_text")
                )

                Surface(
                    color = healthTint.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, healthTint.copy(alpha = 0.45f)),
                    modifier = Modifier.testTag("creta_studio_health_badge")
                ) {
                    Text(
                        text = healthLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = healthTint,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = showcaseTitle,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = if (isCompact) 18.sp else 22.sp
                    ),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("creta_studio_vehicle_name")
                )
                Text(
                    text = variantSubtitle.ifBlank { stringResource(R.string.creta_studio_tagline) },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("creta_studio_tagline")
                )
            }

            // Live specs 2x2 grid bound directly to VehicleProfile
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CretaSpecChip(
                        label = stringResource(R.string.creta_studio_odometer_label),
                        value = odometerText,
                        modifier = Modifier.weight(1f)
                    )
                    CretaSpecChip(
                        label = stringResource(R.string.creta_studio_fuel_label),
                        value = fuelLabel,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CretaSpecChip(
                        label = stringResource(R.string.creta_studio_rto_label),
                        value = rtoCity.ifBlank { registrationNumber.ifBlank { "Not set" } },
                        modifier = Modifier.weight(1f)
                    )
                    CretaSpecChip(
                        label = stringResource(R.string.creta_studio_colour_label),
                        value = colourLabel,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(if (isCompact) 8.dp else 12.dp))

        // Working navigation buttons (>= 48.dp touch target)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CretaStudioActionChip(
                    label = stringResource(R.string.creta_studio_action_care),
                    icon = AutoDeckKiaVehicleMediaGlyphs.car(),
                    onClick = onOpenVehicleCare,
                    testTag = "creta_studio_action_care",
                    accent = true,
                    modifier = Modifier.weight(1f)
                )
                CretaStudioActionChip(
                    label = stringResource(R.string.creta_studio_action_service),
                    icon = AutoDeckKiaVehicleMediaGlyphs.wrench(),
                    onClick = onOpenServiceHistory,
                    testTag = "creta_studio_action_service",
                    modifier = Modifier.weight(1f)
                )
                CretaStudioActionChip(
                    label = stringResource(R.string.creta_studio_action_docs),
                    icon = AutoDeckKiaVehicleMediaGlyphs.document(),
                    onClick = onOpenDocuments,
                    testTag = "creta_studio_action_docs",
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CretaStudioActionChip(
                    label = stringResource(R.string.creta_studio_action_budget),
                    icon = AutoDeckKiaNavGlyphs.layers(),
                    onClick = onOpenBudget,
                    testTag = "creta_studio_action_budget",
                    modifier = Modifier.weight(1f)
                )
                CretaStudioActionChip(
                    label = stringResource(R.string.creta_studio_action_mileage),
                    icon = AutoDeckKiaVehicleMediaGlyphs.fuel(),
                    onClick = onOpenMileage,
                    testTag = "creta_studio_action_mileage",
                    modifier = Modifier.weight(1f)
                )
                CretaStudioActionChip(
                    label = stringResource(R.string.creta_studio_action_profile),
                    icon = AutoDeckKiaNavGlyphs.edit(),
                    onClick = onEditProfile,
                    testTag = "creta_studio_action_profile",
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                text = stringResource(R.string.creta_studio_3d_note),
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CretaSpecChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(palette.panelElevated.copy(alpha = 0.65f))
            .border(BorderStroke(1.dp, palette.borderSubtle), shape)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
            maxLines = 1
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CretaStudioActionChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
    accent: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val shape = RoundedCornerShape(12.dp)
    Surface(
        onClick = onClick,
        shape = shape,
        color = if (accent) palette.accentContainer else palette.panelElevated.copy(alpha = 0.72f),
        border = BorderStroke(
            width = 1.dp,
            color = if (accent) palette.accent.copy(alpha = 0.65f) else palette.borderSubtle
        ),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (accent) palette.accent else palette.iconPrimary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (accent) palette.accent else palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
