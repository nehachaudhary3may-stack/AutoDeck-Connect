package com.example.ui.drivemode

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.drivemode.DrivingModeAutomationConfig
import com.example.drivemode.DrivingModeId
import com.example.drivemode.DrivingModeProfile
import com.example.drivemode.DrivingModeShortcut
import com.example.drivemode.SmartDrivingModesConfig
import com.example.drivemode.SmartDrivingModesEngine
import com.example.profiles.DriverProfile
import com.example.profiles.DriverProfilesStoreState
import com.example.system.BrightnessUiState
import com.example.system.LocalUiSoundFeedback
import com.example.trip.TripGpsStatus
import com.example.trip.TripTelemetryState
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground
import java.util.Calendar

@Composable
fun SmartDrivingModesScreen(
    config: SmartDrivingModesConfig,
    brightnessState: BrightnessUiState,
    tripTelemetry: TripTelemetryState,
    onActivateMode: (DrivingModeId, String) -> Unit,
    onSaveProfile: (DrivingModeProfile) -> Unit,
    onResetProfile: (DrivingModeId) -> Unit,
    onUpdateAutomation: (DrivingModeAutomationConfig) -> Unit,
    onShortcutClick: (DrivingModeShortcut) -> Unit,
    onRequestWriteSettings: () -> Unit,
    onOpenDriveModeCockpit: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    currentHourOverride: Int? = null,
    driverProfilesState: DriverProfilesStoreState = DriverProfilesStoreState.initial(),
    isVehicleMoving: Boolean = false,
    onOpenDriverProfiles: () -> Unit = {},
    onOpenPassengerDashboard: () -> Unit = {},
    onApplyDriverProfileLink: (String) -> Unit = {}
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    var editingMode by remember { mutableStateOf<DrivingModeId?>(null) }

    val localHour = remember(currentHourOverride) {
        currentHourOverride ?: Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    }
    val suggestion = remember(config, localHour, tripTelemetry, isVehicleMoving) {
        SmartDrivingModesEngine.evaluateSuggestedMode(config, localHour, tripTelemetry, isVehicleMoving)
    }
    val activeProfile = remember(config) { config.activeProfile() }
    val activeDriver = remember(driverProfilesState) { driverProfilesState.activeProfile() }
    val driverLookup = remember(driverProfilesState) {
        driverProfilesState.profiles.associateBy { it.id }
    }
    val preferredDriver = remember(activeProfile, driverLookup) {
        activeProfile.preferredDriverProfileId
            .takeIf { it.isNotBlank() }
            ?.let { driverLookup[it] }
    }

    BackHandler(onBack = onBack)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .testTag("smart_driving_modes_screen")
    ) {
        ThemeDecorativeBackground(palette = palette, intensity = 0.72f)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top OEM Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(
                    onClick = { playUiClick(); onBack() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("driving_modes_back_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                        contentDescription = stringResource(R.string.cd_back),
                        tint = palette.iconPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.driving_modes_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Active: ${config.activeMode.title} • Driver: ${activeDriver.name} • Via ${config.lastSwitchSource}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = { playUiClick(); onOpenDriveModeCockpit() },
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("driving_modes_open_cockpit_button")
                ) {
                    Icon(AutoDeckKiaVehicleMediaGlyphs.car(), contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Drive View", maxLines = 1)
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 270.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("driving_modes_grid")
            ) {
                // Honest Launcher-Only Scope Disclaimer
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.panelMid,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("driving_modes_disclaimer_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.info(),
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = stringResource(R.string.driving_modes_launcher_only_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                }

                // Active Motion Safety Guard Banner
                if (isVehicleMoving) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = palette.warningAmber.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, palette.warningAmber.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("driving_modes_motion_safety_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaNavGlyphs.shield(filled = true),
                                    contentDescription = null,
                                    tint = palette.warningAmber,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.drive_exp_motion_guard_title),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = stringResource(R.string.drive_exp_motion_guard_body),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                // Suggested Mode Banner (only from real, supported triggers!)
                if (suggestion != null) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        AnimatedVisibility(
                            visible = true,
                            enter = fadeIn(tween(220)),
                            exit = fadeOut(tween(180))
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = palette.accentContainer,
                                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("driving_mode_suggestion_card")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = AutoDeckKiaNavGlyphs.sparkles(),
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${suggestion.triggerLabel}: Switch to ${suggestion.modeId.title}?",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = palette.textPrimary
                                        )
                                        Text(
                                            text = suggestion.reason,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textSecondary
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            playUiClick()
                                            onActivateMode(suggestion.modeId, suggestion.triggerLabel)
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = palette.accent,
                                            contentColor = palette.onAccent
                                        ),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("driving_mode_apply_suggestion")
                                    ) {
                                        Text("Switch", maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }

                // Brightness Permission Card (honest Android check)
                if (!brightnessState.canWriteSystemSettings) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = palette.panelMid,
                            border = BorderStroke(1.dp, palette.warningAmber.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaVehicleMediaGlyphs.sun(),
                                    contentDescription = null,
                                    tint = palette.warningAmber,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "System brightness permission not granted. Profiles apply theme, clock, layout, sound & in-app window brightness.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = { playUiClick(); onRequestWriteSettings() },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Text("Allow", maxLines = 1)
                                }
                            }
                        }
                    }
                }

                // Section Header: Core Drive Experience Profiles
                item(span = { GridItemSpan(maxLineSpan) }) {
                    SectionHeading(
                        title = stringResource(R.string.drive_exp_featured_section),
                        subtitle = stringResource(R.string.drive_exp_featured_subtitle)
                    )
                }

                // 4 Featured Drive Experience Profiles
                items(DrivingModeId.featuredExperiences, key = { it.key }) { modeId ->
                    val profile = config.profileFor(modeId)
                    val isActive = config.activeMode == modeId
                    val linkedDriverName = profile.preferredDriverProfileId
                        .takeIf { it.isNotBlank() }
                        ?.let { driverLookup[it]?.name }
                    DrivingModeProfileCard(
                        profile = profile,
                        isActive = isActive,
                        isVehicleMoving = isVehicleMoving,
                        linkedDriverName = linkedDriverName,
                        onActivate = { onActivateMode(modeId, "Manual") },
                        onCustomize = { editingMode = modeId },
                        onOpenPassengerDashboard = if (modeId == DrivingModeId.PASSENGER) {
                            onOpenPassengerDashboard
                        } else {
                            null
                        }
                    )
                }

                // Active Profile Shortcuts Strip
                item(span = { GridItemSpan(maxLineSpan) }) {
                    ActiveProfileShortcutsCard(
                        activeMode = config.activeMode,
                        shortcuts = activeProfile.preferredShortcuts,
                        isVehicleMoving = isVehicleMoving,
                        onShortcutClick = onShortcutClick
                    )
                }

                // Driver Profile Studio Integration Card
                item(span = { GridItemSpan(maxLineSpan) }) {
                    DriverProfileIntegrationCard(
                        activeDriver = activeDriver,
                        preferredDriver = preferredDriver,
                        activeModeTitle = config.activeMode.title,
                        onOpenDriverProfiles = onOpenDriverProfiles,
                        onApplyPreferredDriver = { id -> onApplyDriverProfileLink(id) }
                    )
                }

                // Section Header: Additional Driving Modes
                item(span = { GridItemSpan(maxLineSpan) }) {
                    SectionHeading(
                        title = stringResource(R.string.drive_exp_additional_section),
                        subtitle = stringResource(R.string.drive_exp_additional_subtitle)
                    )
                }

                // Existing Additional Modes (CITY, HIGHWAY, PARKING)
                items(DrivingModeId.additionalModes, key = { it.key }) { modeId ->
                    val profile = config.profileFor(modeId)
                    val isActive = config.activeMode == modeId
                    val linkedDriverName = profile.preferredDriverProfileId
                        .takeIf { it.isNotBlank() }
                        ?.let { driverLookup[it]?.name }
                    DrivingModeProfileCard(
                        profile = profile,
                        isActive = isActive,
                        isVehicleMoving = isVehicleMoving,
                        linkedDriverName = linkedDriverName,
                        onActivate = { onActivateMode(modeId, "Manual") },
                        onCustomize = { editingMode = modeId },
                        onOpenPassengerDashboard = null
                    )
                }

                // Reliable Supported Automation Triggers
                item(span = { GridItemSpan(maxLineSpan) }) {
                    AutomationTriggersCard(
                        automation = config.automation,
                        tripTelemetry = tripTelemetry,
                        onUpdateAutomation = onUpdateAutomation
                    )
                }
            }
        }
    }

    editingMode?.let { modeId ->
        DrivingModeEditorDialog(
            initialProfile = config.profileFor(modeId),
            canWriteSystemSettings = brightnessState.canWriteSystemSettings,
            driverProfiles = driverProfilesState.profiles,
            isVehicleMoving = isVehicleMoving,
            onSave = { updated ->
                onSaveProfile(updated)
                editingMode = null
            },
            onResetToDefault = {
                onResetProfile(modeId)
            },
            onDismiss = { editingMode = null }
        )
    }
}

@Composable
private fun SectionHeading(
    title: String,
    subtitle: String
) {
    val palette = LocalAutoDeckTheme.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, start = 2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = palette.textPrimary
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary
        )
    }
}

@Composable
private fun DrivingModeProfileCard(
    profile: DrivingModeProfile,
    isActive: Boolean,
    isVehicleMoving: Boolean,
    linkedDriverName: String?,
    onActivate: () -> Unit,
    onCustomize: () -> Unit,
    onOpenPassengerDashboard: (() -> Unit)?
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val icon = when (profile.modeId) {
        DrivingModeId.NORMAL -> AutoDeckKiaVehicleMediaGlyphs.car(filled = isActive)
        DrivingModeId.CITY -> AutoDeckKiaNavGlyphs.map(filled = isActive)
        DrivingModeId.HIGHWAY -> AutoDeckKiaNavGlyphs.navigation(filled = isActive)
        DrivingModeId.NIGHT -> AutoDeckKiaVehicleMediaGlyphs.moon(filled = isActive)
        DrivingModeId.LONG_JOURNEY -> AutoDeckKiaNavGlyphs.trip(filled = isActive)
        DrivingModeId.PASSENGER -> AutoDeckKiaVehicleMediaGlyphs.headphones(filled = isActive)
        DrivingModeId.PARKING -> AutoDeckKiaNavGlyphs.parking(filled = isActive)
    }
    val cardContainer by animateColorAsState(
        targetValue = if (isActive) palette.accentContainer.copy(alpha = 0.72f) else palette.panelMid,
        animationSpec = tween(220),
        label = "drive_mode_card_bg"
    )
    val cardBorder by animateColorAsState(
        targetValue = if (isActive) palette.accent else palette.borderSubtle,
        animationSpec = tween(220),
        label = "drive_mode_card_border"
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = cardContainer,
        border = BorderStroke(
            width = if (isActive) 2.dp else 1.dp,
            color = cardBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("driving_mode_card_${profile.modeId.key}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isActive) palette.accent else palette.panelElevated,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = profile.modeId.title,
                            tint = if (isActive) palette.onAccent else palette.accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = profile.modeId.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1
                    )
                    Text(
                        text = profile.modeId.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (isActive) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = palette.statusGreen.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, palette.statusGreen.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = stringResource(R.string.driving_modes_active),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.statusGreen,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            // Summary pills showing real configured preferences
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (profile.applyBrightness) {
                    ProfileSummaryPill("${profile.brightnessPercent}% bright")
                }
                if (profile.applyTheme) {
                    ProfileSummaryPill(profile.themeId.displayName)
                }
                if (profile.minimalDashboard) {
                    ProfileSummaryPill("Minimal UI")
                }
                if (profile.applyClockStyle) {
                    ProfileSummaryPill(profile.clockStyle.displayName)
                }
                if (profile.applySoundPreferences) {
                    ProfileSummaryPill(if (profile.uiSoundsEnabled) "UI Sound ${profile.uiSoundVolumePercent}%" else "UI Muted")
                }
                if (profile.modeId == DrivingModeId.PASSENGER && profile.ambientSoundEnabled) {
                    ProfileSummaryPill("Ambient Sound")
                }
                if (profile.modeId == DrivingModeId.PASSENGER && isVehicleMoving) {
                    ProfileSummaryPill("Motion Lock On", highlightWarning = true)
                }
                if (profile.applyPreferredWidgets && profile.preferredWidgetTypes.isNotEmpty()) {
                    ProfileSummaryPill("${profile.preferredWidgetTypes.size} widgets")
                }
                if (!linkedDriverName.isNullOrBlank()) {
                    ProfileSummaryPill("Driver: $linkedDriverName")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { playUiClick(); onActivate() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isActive) palette.panelElevated else palette.accent,
                        contentColor = if (isActive) palette.textPrimary else palette.onAccent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("driving_mode_activate_${profile.modeId.key}")
                ) {
                    Text(
                        text = if (isActive) "Re-apply" else stringResource(R.string.driving_modes_activate),
                        maxLines = 1
                    )
                }
                OutlinedButton(
                    onClick = { playUiClick(); onCustomize() },
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("driving_mode_customize_${profile.modeId.key}")
                ) {
                    Text(stringResource(R.string.driving_modes_customize), maxLines = 1)
                }
            }

            if (onOpenPassengerDashboard != null) {
                OutlinedButton(
                    onClick = { playUiClick(); onOpenPassengerDashboard() },
                    border = BorderStroke(
                        1.dp,
                        if (isVehicleMoving) palette.warningAmber.copy(alpha = 0.6f) else palette.accent.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("driving_mode_open_passenger_dashboard")
                ) {
                    Icon(
                        imageVector = if (isVehicleMoving) AutoDeckKiaNavGlyphs.shield() else AutoDeckKiaVehicleMediaGlyphs.headphones(),
                        contentDescription = null,
                        tint = if (isVehicleMoving) palette.warningAmber else palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isVehicleMoving) {
                            stringResource(R.string.drive_exp_open_passenger_restricted)
                        } else {
                            stringResource(R.string.drive_exp_open_passenger)
                        },
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveProfileShortcutsCard(
    activeMode: DrivingModeId,
    shortcuts: List<DrivingModeShortcut>,
    isVehicleMoving: Boolean,
    onShortcutClick: (DrivingModeShortcut) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        AnimatedContent(
            targetState = activeMode to shortcuts,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
            label = "active_mode_shortcuts_anim"
        ) { (mode, scList) ->
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "${mode.title} Mode Quick Shortcuts",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    scList.forEach { sc ->
                        val restricted = SmartDrivingModesEngine.isShortcutRestrictedWhileMoving(sc, isVehicleMoving)
                        OutlinedButton(
                            onClick = { playUiClick(); onShortcutClick(sc) },
                            border = BorderStroke(
                                1.dp,
                                if (restricted) palette.warningAmber.copy(alpha = 0.5f) else palette.borderSubtle
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("driving_mode_shortcut_${sc.key}")
                        ) {
                            Icon(
                                imageVector = if (restricted) AutoDeckKiaNavGlyphs.shield() else shortcutIcon(sc),
                                contentDescription = null,
                                tint = if (restricted) palette.warningAmber else palette.accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (restricted) "${sc.label} (Locked)" else sc.label,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DriverProfileIntegrationCard(
    activeDriver: DriverProfile,
    preferredDriver: DriverProfile?,
    activeModeTitle: String,
    onOpenDriverProfiles: () -> Unit,
    onApplyPreferredDriver: (String) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val showSwitchLink = preferredDriver != null && preferredDriver.id != activeDriver.id

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("driving_modes_driver_profile_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.accentContainer,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.person(filled = true),
                            contentDescription = activeDriver.name,
                            tint = palette.accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.drive_exp_driver_studio_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    Text(
                        text = if (preferredDriver != null) {
                            "Active driver: ${activeDriver.name} • $activeModeTitle links to ${preferredDriver.name}"
                        } else {
                            "Active driver: ${activeDriver.name} • Customize profiles to link dashboards, clocks & audio."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (preferredDriver != null && showSwitchLink) {
                    Button(
                        onClick = { playUiClick(); onApplyPreferredDriver(preferredDriver.id) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("driving_modes_switch_linked_driver")
                    ) {
                        Text("Switch to ${preferredDriver.name}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                OutlinedButton(
                    onClick = { playUiClick(); onOpenDriverProfiles() },
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("driving_modes_open_driver_profiles_button")
                ) {
                    Text(stringResource(R.string.drive_exp_open_driver_studio), maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun ProfileSummaryPill(
    label: String,
    highlightWarning: Boolean = false
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (highlightWarning) palette.warningAmber.copy(alpha = 0.14f) else palette.panelElevated,
        border = BorderStroke(
            1.dp,
            if (highlightWarning) palette.warningAmber.copy(alpha = 0.5f) else palette.borderSubtle
        )
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (highlightWarning) palette.warningAmber else palette.textSecondary,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun AutomationTriggersCard(
    automation: DrivingModeAutomationConfig,
    tripTelemetry: TripTelemetryState,
    onUpdateAutomation: (DrivingModeAutomationConfig) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val gpsLabel = when (tripTelemetry.gpsStatus) {
        TripGpsStatus.LIVE -> "GPS Live (${tripTelemetry.currentSpeedKmh.toInt()} km/h)"
        TripGpsStatus.SEARCHING -> "Searching for GPS signal"
        TripGpsStatus.GPS_DISABLED -> "Location / GPS off — trigger paused"
        TripGpsStatus.PERMISSION_REQUIRED -> "Location permission required"
        TripGpsStatus.GPS_UNAVAILABLE -> "GPS unavailable on this unit"
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("driving_mode_automation_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.driving_modes_automation_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )

            // Night Schedule (Reliable Android system clock)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.driving_modes_night_schedule),
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Suggests Night Mode between ${SmartDrivingModesEngine.formatHour(automation.nightStartHour)} and ${SmartDrivingModesEngine.formatHour(automation.nightEndHour)} using system time.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
                Switch(
                    checked = automation.nightScheduleEnabled,
                    onCheckedChange = {
                        playUiClick()
                        onUpdateAutomation(automation.copy(nightScheduleEnabled = it))
                    },
                    modifier = Modifier.testTag("driving_mode_night_schedule_switch")
                )
            }

            if (automation.nightScheduleEnabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HourStepper(
                        label = "Start",
                        hour = automation.nightStartHour,
                        onDelta = { delta ->
                            onUpdateAutomation(automation.copy(nightStartHour = (automation.nightStartHour + delta + 24) % 24))
                        },
                        modifier = Modifier.weight(1f)
                    )
                    HourStepper(
                        label = "End",
                        hour = automation.nightEndHour,
                        onDelta = { delta ->
                            onUpdateAutomation(automation.copy(nightEndHour = (automation.nightEndHour + delta + 24) % 24))
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // GPS Speed Suggestion (Strictly opt-in & honest!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.driving_modes_gps_suggestion),
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "$gpsLabel • Suggests Parking/City/Highway via GPS only. Never auto-enables Passenger Mode or distracting media while moving.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
                Switch(
                    checked = automation.gpsSpeedSuggestionEnabled,
                    onCheckedChange = {
                        playUiClick()
                        onUpdateAutomation(automation.copy(gpsSpeedSuggestionEnabled = it))
                    },
                    modifier = Modifier.testTag("driving_mode_gps_suggestion_switch")
                )
            }
        }
    }
}

@Composable
private fun HourStepper(
    label: String,
    hour: Int,
    onDelta: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = palette.panelElevated,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(
                onClick = { onDelta(-1) },
                modifier = Modifier.minimumInteractiveComponentSize()
            ) { Text("-") }
            Text(
                text = "$label ${SmartDrivingModesEngine.formatHour(hour)}",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = palette.textPrimary
            )
            TextButton(
                onClick = { onDelta(1) },
                modifier = Modifier.minimumInteractiveComponentSize()
            ) { Text("+") }
        }
    }
}

@Composable
private fun shortcutIcon(sc: DrivingModeShortcut): ImageVector = when (sc) {
    DrivingModeShortcut.MAPS -> AutoDeckKiaNavGlyphs.map()
    DrivingModeShortcut.MUSIC -> AutoDeckKiaVehicleMediaGlyphs.musicNote()
    DrivingModeShortcut.PHONE -> AutoDeckKiaVehicleMediaGlyphs.phone()
    DrivingModeShortcut.PARKING -> AutoDeckKiaNavGlyphs.parking()
    DrivingModeShortcut.TRIP_COMPUTER -> AutoDeckKiaNavGlyphs.trip()
    DrivingModeShortcut.JOURNEY_JOURNAL -> AutoDeckKiaNavGlyphs.trip(filled = true)
    DrivingModeShortcut.FUEL_FINDER -> AutoDeckKiaVehicleMediaGlyphs.fuel()
    DrivingModeShortcut.VEHICLE_CARE -> AutoDeckKiaVehicleMediaGlyphs.wrench()
    DrivingModeShortcut.MEDIA_LIBRARY -> AutoDeckKiaVehicleMediaGlyphs.folder()
    DrivingModeShortcut.AMBIENT_SOUND -> AutoDeckKiaVehicleMediaGlyphs.equalizer()
    DrivingModeShortcut.PASSENGER_DASHBOARD -> AutoDeckKiaVehicleMediaGlyphs.headphones()
    DrivingModeShortcut.SPLIT_SCREEN -> AutoDeckKiaNavGlyphs.layers()
    DrivingModeShortcut.WIDGET_STUDIO -> AutoDeckKiaNavGlyphs.widgets()
    DrivingModeShortcut.WEATHER -> AutoDeckKiaVehicleMediaGlyphs.cloud()
    DrivingModeShortcut.CONNECTIVITY -> AutoDeckKiaVehicleMediaGlyphs.wifi(connected = true)
}
