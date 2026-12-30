package com.example.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CustomVehicleDocument
import com.example.data.FuelType
import com.example.data.VehicleDateHelper
import com.example.data.VehicleProfile
import com.example.data.VehicleProfileStorageCodec
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemPanelCard
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground
import java.util.Locale
import java.util.UUID

enum class VehicleOnboardingStep(val index: Int, val titleRes: Int) {
    DRIVER(0, R.string.onboarding_step_driver),
    VEHICLE(1, R.string.onboarding_step_vehicle),
    REGISTRATION(2, R.string.onboarding_step_registration),
    DOCUMENTS(3, R.string.onboarding_step_documents),
    REVIEW(4, R.string.onboarding_step_review)
}

@Composable
fun VehicleOnboardingScreen(
    initialProfile: VehicleProfile,
    isEditMode: Boolean,
    onSaveProfile: (VehicleProfile) -> Unit,
    onDismissEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    var currentStepIndex by rememberSaveable { mutableIntStateOf(0) }
    var draftJson by rememberSaveable {
        mutableStateOf(VehicleProfileStorageCodec.encode(initialProfile))
    }
    var draft by remember(initialProfile) { mutableStateOf(initialProfile) }

    LaunchedEffect(initialProfile) {
        val decoded = VehicleProfileStorageCodec.decode(draftJson)
        draft = if (decoded == VehicleProfile() && initialProfile != VehicleProfile()) {
            initialProfile
        } else {
            decoded
        }
    }

    fun updateDraft(updated: VehicleProfile) {
        draft = updated
        draftJson = VehicleProfileStorageCodec.encode(updated)
    }

    val currentStep = VehicleOnboardingStep.entries[currentStepIndex.coerceIn(0, VehicleOnboardingStep.entries.lastIndex)]
    val totalSteps = VehicleOnboardingStep.entries.size

    BackHandler(enabled = currentStepIndex > 0 || isEditMode) {
        if (currentStepIndex > 0) {
            currentStepIndex -= 1
        } else if (isEditMode) {
            onDismissEdit()
        }
    }

    val animatedProgress by animateFloatAsState(
        targetValue = (currentStepIndex + 1).toFloat() / totalSteps.toFloat(),
        animationSpec = tween(durationMillis = 280),
        label = "onboarding_progress"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .testTag("vehicle_onboarding_screen")
    ) {
        ThemeDecorativeBackground(
            palette = palette,
            intensity = 0.72f,
            modifier = Modifier.fillMaxSize()
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 1040.dp)
                .align(Alignment.Center)
        ) {
            // OEM Header + Step Progress Bar
            OnboardingHeaderBar(
                isEditMode = isEditMode,
                currentStep = currentStep,
                totalSteps = totalSteps,
                progress = animatedProgress,
                onSelectStep = { target ->
                    if (isEditMode || target.index <= currentStepIndex) {
                        playUiClick()
                        currentStepIndex = target.index
                    }
                },
                onCancelEdit = {
                    playUiClick()
                    onDismissEdit()
                }
            )

            // Active Step Content
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                AnimatedContent(
                    targetState = currentStep,
                    transitionSpec = {
                        val forward = targetState.index >= initialState.index
                        val slideIn = slideInHorizontally(animationSpec = tween(220)) { w ->
                            if (forward) w / 4 else -w / 4
                        } + fadeIn(animationSpec = tween(200))
                        val slideOut = slideOutHorizontally(animationSpec = tween(180)) { w ->
                            if (forward) -w / 5 else w / 5
                        } + fadeOut(animationSpec = tween(160))
                        slideIn togetherWith slideOut
                    },
                    label = "onboarding_step_content"
                ) { step ->
                    val scrollState = rememberScrollState()
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                            .padding(vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        when (step) {
                            VehicleOnboardingStep.DRIVER -> DriverStepContent(
                                profile = draft,
                                onUpdate = ::updateDraft
                            )

                            VehicleOnboardingStep.VEHICLE -> VehicleStepContent(
                                profile = draft,
                                onUpdate = ::updateDraft
                            )

                            VehicleOnboardingStep.REGISTRATION -> RegistrationStepContent(
                                profile = draft,
                                onUpdate = ::updateDraft
                            )

                            VehicleOnboardingStep.DOCUMENTS -> DocumentsStepContent(
                                profile = draft,
                                onUpdate = ::updateDraft
                            )

                            VehicleOnboardingStep.REVIEW -> ReviewStepContent(
                                profile = draft,
                                onJumpToStep = { target ->
                                    currentStepIndex = target.index
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }

            // Bottom Action Controls: Back, Skip Optional, Save & Continue / Finish
            OnboardingBottomBar(
                currentStep = currentStep,
                isEditMode = isEditMode,
                onBackClick = {
                    playUiClick()
                    if (currentStepIndex > 0) {
                        currentStepIndex -= 1
                    } else if (isEditMode) {
                        onDismissEdit()
                    }
                },
                onSkipOptionalClick = {
                    playUiClick()
                    if (currentStepIndex < totalSteps - 1) {
                        currentStepIndex += 1
                    }
                },
                onSaveAndContinueClick = {
                    playUiClick()
                    if (currentStepIndex < totalSteps - 1) {
                        currentStepIndex += 1
                    } else {
                        onSaveProfile(draft.sanitized().copy(isConfigured = true))
                    }
                }
            )
        }
    }
}

@Composable
private fun OnboardingHeaderBar(
    isEditMode: Boolean,
    currentStep: VehicleOnboardingStep,
    totalSteps: Int,
    progress: Float,
    onSelectStep: (VehicleOnboardingStep) -> Unit,
    onCancelEdit: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(
                        if (isEditMode) R.string.onboarding_title_edit else R.string.onboarding_title_first_time
                    ),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(
                        if (isEditMode) R.string.onboarding_subtitle_edit else R.string.onboarding_subtitle_first_time
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = palette.accentContainer.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = stringResource(
                            R.string.onboarding_step_progress,
                            currentStep.index + 1,
                            totalSteps
                        ),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.textPrimary,
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("onboarding_step_progress_label")
                    )
                }

                if (isEditMode) {
                    OutlinedButton(
                        onClick = onCancelEdit,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("onboarding_cancel_edit_button")
                    ) {
                        Text(text = stringResource(R.string.onboarding_btn_cancel))
                    }
                }
            }
        }

        LinearProgressIndicator(
            progress = { progress },
            color = palette.accent,
            trackColor = palette.sliderTrackBg,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .testTag("onboarding_progress_bar")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            VehicleOnboardingStep.entries.forEach { step ->
                val isCurrent = step == currentStep
                val isVisitedOrEditable = isEditMode || step.index <= currentStep.index
                val pillBorder = if (isCurrent) palette.accent else palette.borderSubtle
                val pillBg = when {
                    isCurrent -> palette.accentContainer
                    step.index < currentStep.index -> palette.panelElevated.copy(alpha = 0.72f)
                    else -> palette.panelMid.copy(alpha = 0.45f)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .background(pillBg)
                        .border(BorderStroke(1.dp, pillBorder), RoundedCornerShape(10.dp))
                        .clickable(
                            enabled = isVisitedOrEditable,
                            indication = ripple(color = palette.accent.copy(alpha = 0.2f)),
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                        ) {
                            onSelectStep(step)
                        }
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                        .testTag("onboarding_step_pill_${step.index + 1}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${step.index + 1}. ${stringResource(step.titleRes)}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (isCurrent) palette.textPrimary else palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun DriverStepContent(
    profile: VehicleProfile,
    onUpdate: (VehicleProfile) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    OemPanelCard(cornerRadius = 18.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.person(),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(24.dp)
                )
                Column {
                    Text(
                        text = stringResource(R.string.onboarding_driver_heading),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    Text(
                        text = stringResource(R.string.onboarding_driver_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }
            }

            OnboardingTextField(
                value = profile.driverName,
                onValueChange = { updated ->
                    onUpdate(profile.copy(driverName = updated.replace("\n", "").take(48)))
                },
                label = stringResource(R.string.onboarding_driver_name_label),
                placeholder = stringResource(R.string.onboarding_driver_name_hint),
                leadingIcon = AutoDeckKiaNavGlyphs.person(),
                imeAction = ImeAction.Done,
                testTag = "onboarding_driver_name_input"
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VehicleStepContent(
    profile: VehicleProfile,
    onUpdate: (VehicleProfile) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    OemPanelCard(cornerRadius = 18.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.car(),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(24.dp)
                )
                Column {
                    Text(
                        text = stringResource(R.string.onboarding_vehicle_heading),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    Text(
                        text = stringResource(R.string.onboarding_vehicle_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val twoColumns = maxWidth >= 640.dp
                if (twoColumns) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OnboardingTextField(
                                value = profile.manufacturer,
                                onValueChange = { onUpdate(profile.copy(manufacturer = it.take(48))) },
                                label = stringResource(R.string.onboarding_manufacturer_label),
                                placeholder = stringResource(R.string.onboarding_manufacturer_hint),
                                leadingIcon = AutoDeckKiaVehicleMediaGlyphs.car(),
                                testTag = "onboarding_manufacturer_input",
                                modifier = Modifier.weight(1f)
                            )
                            OnboardingTextField(
                                value = profile.model,
                                onValueChange = { onUpdate(profile.copy(model = it.take(48))) },
                                label = stringResource(R.string.onboarding_model_label),
                                placeholder = stringResource(R.string.onboarding_model_hint),
                                testTag = "onboarding_model_input",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        QuickSuggestionChipsRow(
                            options = VehicleProfile.SUGGESTED_MANUFACTURERS,
                            selectedValue = profile.manufacturer,
                            onSelect = { onUpdate(profile.copy(manufacturer = it)) },
                            tagPrefix = "onboarding_make_chip"
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OnboardingTextField(
                                value = profile.variant,
                                onValueChange = { onUpdate(profile.copy(variant = it.take(48))) },
                                label = stringResource(R.string.onboarding_variant_label),
                                placeholder = stringResource(R.string.onboarding_variant_hint),
                                testTag = "onboarding_variant_input",
                                modifier = Modifier.weight(1f)
                            )
                            OnboardingTextField(
                                value = profile.manufacturingYear,
                                onValueChange = { raw ->
                                    onUpdate(profile.copy(manufacturingYear = raw.filter { it.isDigit() }.take(4)))
                                },
                                label = stringResource(R.string.onboarding_year_label),
                                placeholder = stringResource(R.string.onboarding_year_hint),
                                keyboardType = KeyboardType.Number,
                                capitalization = KeyboardCapitalization.None,
                                testTag = "onboarding_year_input",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OnboardingTextField(
                            value = profile.vehicleColour,
                            onValueChange = { onUpdate(profile.copy(vehicleColour = it.take(36))) },
                            label = stringResource(R.string.onboarding_colour_label),
                            placeholder = stringResource(R.string.onboarding_colour_hint),
                            leadingIcon = AutoDeckKiaNavGlyphs.palette(),
                            imeAction = ImeAction.Done,
                            testTag = "onboarding_colour_input"
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OnboardingTextField(
                            value = profile.manufacturer,
                            onValueChange = { onUpdate(profile.copy(manufacturer = it.take(48))) },
                            label = stringResource(R.string.onboarding_manufacturer_label),
                            placeholder = stringResource(R.string.onboarding_manufacturer_hint),
                            leadingIcon = AutoDeckKiaVehicleMediaGlyphs.car(),
                            testTag = "onboarding_manufacturer_input"
                        )
                        QuickSuggestionChipsRow(
                            options = VehicleProfile.SUGGESTED_MANUFACTURERS,
                            selectedValue = profile.manufacturer,
                            onSelect = { onUpdate(profile.copy(manufacturer = it)) },
                            tagPrefix = "onboarding_make_chip"
                        )
                        OnboardingTextField(
                            value = profile.model,
                            onValueChange = { onUpdate(profile.copy(model = it.take(48))) },
                            label = stringResource(R.string.onboarding_model_label),
                            placeholder = stringResource(R.string.onboarding_model_hint),
                            testTag = "onboarding_model_input"
                        )
                        OnboardingTextField(
                            value = profile.variant,
                            onValueChange = { onUpdate(profile.copy(variant = it.take(48))) },
                            label = stringResource(R.string.onboarding_variant_label),
                            placeholder = stringResource(R.string.onboarding_variant_hint),
                            testTag = "onboarding_variant_input"
                        )
                        OnboardingTextField(
                            value = profile.manufacturingYear,
                            onValueChange = { raw ->
                                onUpdate(profile.copy(manufacturingYear = raw.filter { it.isDigit() }.take(4)))
                            },
                            label = stringResource(R.string.onboarding_year_label),
                            placeholder = stringResource(R.string.onboarding_year_hint),
                            keyboardType = KeyboardType.Number,
                            capitalization = KeyboardCapitalization.None,
                            testTag = "onboarding_year_input"
                        )
                        OnboardingTextField(
                            value = profile.vehicleColour,
                            onValueChange = { onUpdate(profile.copy(vehicleColour = it.take(36))) },
                            label = stringResource(R.string.onboarding_colour_label),
                            placeholder = stringResource(R.string.onboarding_colour_hint),
                            leadingIcon = AutoDeckKiaNavGlyphs.palette(),
                            imeAction = ImeAction.Done,
                            testTag = "onboarding_colour_input"
                        )
                    }
                }
            }

            QuickSuggestionChipsRow(
                options = VehicleProfile.SUGGESTED_COLOURS,
                selectedValue = profile.vehicleColour,
                onSelect = { onUpdate(profile.copy(vehicleColour = it)) },
                tagPrefix = "onboarding_colour_chip"
            )

            Text(
                text = stringResource(R.string.onboarding_fuel_type_label),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FuelType.entries.forEach { fuel ->
                    val selected = profile.fuelType == fuel
                    FilterChip(
                        selected = selected,
                        onClick = {
                            playUiClick()
                            onUpdate(profile.copy(fuelType = fuel))
                        },
                        label = { Text(text = fuel.label, maxLines = 1) },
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
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("onboarding_fuel_chip_${fuel.key}")
                    )
                }
            }
        }
    }
}

@Composable
private fun RegistrationStepContent(
    profile: VehicleProfile,
    onUpdate: (VehicleProfile) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    OemPanelCard(cornerRadius = 18.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.document(),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(24.dp)
                )
                Column {
                    Text(
                        text = stringResource(R.string.onboarding_registration_heading),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    Text(
                        text = stringResource(R.string.onboarding_registration_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }
            }

            OnboardingTextField(
                value = profile.registrationNumber,
                onValueChange = { raw ->
                    val normalized = raw.uppercase(Locale.US).replace("\n", "").take(24)
                    val extractedRto = VehicleDateHelper.extractRtoCodeFromRegistration(normalized)
                    val nextRto = if (profile.rtoRegistrationCode.isBlank() && extractedRto.isNotBlank()) {
                        extractedRto
                    } else {
                        profile.rtoRegistrationCode
                    }
                    onUpdate(
                        profile.copy(
                            registrationNumber = normalized,
                            rtoRegistrationCode = nextRto
                        )
                    )
                },
                label = stringResource(R.string.onboarding_reg_number_label),
                placeholder = stringResource(R.string.onboarding_reg_number_hint),
                leadingIcon = AutoDeckKiaNavGlyphs.pin(),
                capitalization = KeyboardCapitalization.Characters,
                testTag = "onboarding_reg_number_input"
            )

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val twoColumns = maxWidth >= 640.dp
                if (twoColumns) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OnboardingTextField(
                                value = profile.rtoRegistrationCode,
                                onValueChange = { raw ->
                                    onUpdate(
                                        profile.copy(
                                            rtoRegistrationCode = raw.uppercase(Locale.US).take(12)
                                        )
                                    )
                                },
                                label = stringResource(R.string.onboarding_rto_code_label),
                                placeholder = stringResource(R.string.onboarding_rto_code_hint),
                                capitalization = KeyboardCapitalization.Characters,
                                testTag = "onboarding_rto_code_input",
                                modifier = Modifier.weight(1f)
                            )
                            OnboardingTextField(
                                value = profile.rtoRegistrationCity,
                                onValueChange = { raw ->
                                    onUpdate(profile.copy(rtoRegistrationCity = raw.take(48)))
                                },
                                label = stringResource(R.string.onboarding_rto_city_label),
                                placeholder = stringResource(R.string.onboarding_rto_city_hint),
                                leadingIcon = AutoDeckKiaNavGlyphs.locationPin(),
                                testTag = "onboarding_rto_city_input",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OnboardingDateField(
                                value = profile.purchaseDate,
                                onValueChange = { onUpdate(profile.copy(purchaseDate = it)) },
                                label = stringResource(R.string.onboarding_purchase_date_label),
                                testTag = "onboarding_purchase_date_input",
                                modifier = Modifier.weight(1f)
                            )
                            OnboardingDateField(
                                value = profile.registrationDate,
                                onValueChange = { onUpdate(profile.copy(registrationDate = it)) },
                                label = stringResource(R.string.onboarding_registration_date_label),
                                testTag = "onboarding_registration_date_input",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OnboardingTextField(
                            value = profile.rtoRegistrationCode,
                            onValueChange = { raw ->
                                onUpdate(profile.copy(rtoRegistrationCode = raw.uppercase(Locale.US).take(12)))
                            },
                            label = stringResource(R.string.onboarding_rto_code_label),
                            placeholder = stringResource(R.string.onboarding_rto_code_hint),
                            capitalization = KeyboardCapitalization.Characters,
                            testTag = "onboarding_rto_code_input"
                        )
                        OnboardingTextField(
                            value = profile.rtoRegistrationCity,
                            onValueChange = { onUpdate(profile.copy(rtoRegistrationCity = it.take(48))) },
                            label = stringResource(R.string.onboarding_rto_city_label),
                            placeholder = stringResource(R.string.onboarding_rto_city_hint),
                            leadingIcon = AutoDeckKiaNavGlyphs.locationPin(),
                            testTag = "onboarding_rto_city_input"
                        )
                        OnboardingDateField(
                            value = profile.purchaseDate,
                            onValueChange = { onUpdate(profile.copy(purchaseDate = it)) },
                            label = stringResource(R.string.onboarding_purchase_date_label),
                            testTag = "onboarding_purchase_date_input"
                        )
                        OnboardingDateField(
                            value = profile.registrationDate,
                            onValueChange = { onUpdate(profile.copy(registrationDate = it)) },
                            label = stringResource(R.string.onboarding_registration_date_label),
                            testTag = "onboarding_registration_date_input"
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DocumentsStepContent(
    profile: VehicleProfile,
    onUpdate: (VehicleProfile) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    OemPanelCard(cornerRadius = 18.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.document(),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(24.dp)
                )
                Column {
                    Text(
                        text = stringResource(R.string.onboarding_documents_heading),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    Text(
                        text = stringResource(R.string.onboarding_documents_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val twoColumns = maxWidth >= 640.dp
                if (twoColumns) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OnboardingDateField(
                                value = profile.pucExpiryDate,
                                onValueChange = { onUpdate(profile.copy(pucExpiryDate = it)) },
                                label = stringResource(R.string.onboarding_puc_expiry_label),
                                showExpiryBadge = true,
                                testTag = "onboarding_puc_expiry_input",
                                modifier = Modifier.weight(1f)
                            )
                            OnboardingDateField(
                                value = profile.insuranceExpiryDate,
                                onValueChange = { onUpdate(profile.copy(insuranceExpiryDate = it)) },
                                label = stringResource(R.string.onboarding_insurance_expiry_label),
                                showExpiryBadge = true,
                                testTag = "onboarding_insurance_expiry_input",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OnboardingTextField(
                                value = profile.rcInformation,
                                onValueChange = { onUpdate(profile.copy(rcInformation = it.take(80))) },
                                label = stringResource(R.string.onboarding_rc_info_label),
                                placeholder = stringResource(R.string.onboarding_rc_info_hint),
                                testTag = "onboarding_rc_info_input",
                                modifier = Modifier.weight(1f)
                            )
                            OnboardingDateField(
                                value = profile.rcRegistrationExpiryDate,
                                onValueChange = { onUpdate(profile.copy(rcRegistrationExpiryDate = it)) },
                                label = stringResource(R.string.onboarding_rc_reg_expiry_label),
                                showExpiryBadge = true,
                                testTag = "onboarding_rc_reg_expiry_input",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OnboardingDateField(
                            value = profile.rcFitnessExpiryDate,
                            onValueChange = { onUpdate(profile.copy(rcFitnessExpiryDate = it)) },
                            label = stringResource(R.string.onboarding_rc_fitness_expiry_label),
                            showExpiryBadge = true,
                            testTag = "onboarding_rc_fitness_expiry_input"
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OnboardingDateField(
                            value = profile.pucExpiryDate,
                            onValueChange = { onUpdate(profile.copy(pucExpiryDate = it)) },
                            label = stringResource(R.string.onboarding_puc_expiry_label),
                            showExpiryBadge = true,
                            testTag = "onboarding_puc_expiry_input"
                        )
                        OnboardingDateField(
                            value = profile.insuranceExpiryDate,
                            onValueChange = { onUpdate(profile.copy(insuranceExpiryDate = it)) },
                            label = stringResource(R.string.onboarding_insurance_expiry_label),
                            showExpiryBadge = true,
                            testTag = "onboarding_insurance_expiry_input"
                        )
                        OnboardingTextField(
                            value = profile.rcInformation,
                            onValueChange = { onUpdate(profile.copy(rcInformation = it.take(80))) },
                            label = stringResource(R.string.onboarding_rc_info_label),
                            placeholder = stringResource(R.string.onboarding_rc_info_hint),
                            testTag = "onboarding_rc_info_input"
                        )
                        OnboardingDateField(
                            value = profile.rcRegistrationExpiryDate,
                            onValueChange = { onUpdate(profile.copy(rcRegistrationExpiryDate = it)) },
                            label = stringResource(R.string.onboarding_rc_reg_expiry_label),
                            showExpiryBadge = true,
                            testTag = "onboarding_rc_reg_expiry_input"
                        )
                        OnboardingDateField(
                            value = profile.rcFitnessExpiryDate,
                            onValueChange = { onUpdate(profile.copy(rcFitnessExpiryDate = it)) },
                            label = stringResource(R.string.onboarding_rc_fitness_expiry_label),
                            showExpiryBadge = true,
                            testTag = "onboarding_rc_fitness_expiry_input"
                        )
                    }
                }
            }

            // Custom Additional Documents Section
            Surface(
                color = palette.panelElevated.copy(alpha = 0.45f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth()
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
                            text = stringResource(R.string.onboarding_custom_docs_title),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        OutlinedButton(
                            onClick = {
                                playUiClick()
                                onUpdate(
                                    profile.copy(
                                        customDocuments = profile.customDocuments + CustomVehicleDocument(
                                            id = UUID.randomUUID().toString()
                                        )
                                    )
                                )
                            },
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.7f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("onboarding_add_custom_doc_button")
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.add(),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = stringResource(R.string.onboarding_add_custom_doc))
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        VehicleProfile.SUGGESTED_DOCUMENT_NAMES.forEach { presetName ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    playUiClick()
                                    onUpdate(
                                        profile.copy(
                                            customDocuments = profile.customDocuments + CustomVehicleDocument(
                                                id = UUID.randomUUID().toString(),
                                                documentName = presetName
                                            )
                                        )
                                    )
                                },
                                label = { Text(text = "+ $presetName", maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = palette.panelMid.copy(alpha = 0.6f),
                                    labelColor = palette.textSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = false,
                                    borderColor = palette.borderSubtle
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("onboarding_preset_doc_${presetName.lowercase().replace(" ", "_")}")
                            )
                        }
                    }

                    if (profile.customDocuments.isEmpty()) {
                        Text(
                            text = stringResource(R.string.onboarding_custom_docs_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    } else {
                        profile.customDocuments.forEachIndexed { idx, doc ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_custom_doc_row_$idx"),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                OnboardingTextField(
                                    value = doc.documentName,
                                    onValueChange = { updatedName ->
                                        val nextList = profile.customDocuments.toMutableList()
                                        nextList[idx] = doc.copy(documentName = updatedName.take(48))
                                        onUpdate(profile.copy(customDocuments = nextList))
                                    },
                                    label = stringResource(R.string.onboarding_custom_doc_name_label),
                                    placeholder = stringResource(R.string.onboarding_custom_doc_name_hint),
                                    testTag = "onboarding_custom_doc_name_$idx",
                                    modifier = Modifier.weight(1f)
                                )
                                OnboardingDateField(
                                    value = doc.expiryDate,
                                    onValueChange = { updatedDate ->
                                        val nextList = profile.customDocuments.toMutableList()
                                        nextList[idx] = doc.copy(expiryDate = updatedDate)
                                        onUpdate(profile.copy(customDocuments = nextList))
                                    },
                                    label = stringResource(R.string.onboarding_custom_doc_expiry_label),
                                    showExpiryBadge = true,
                                    testTag = "onboarding_custom_doc_expiry_$idx",
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        playUiClick()
                                        val nextList = profile.customDocuments.toMutableList()
                                        nextList.removeAt(idx)
                                        onUpdate(profile.copy(customDocuments = nextList))
                                    },
                                    modifier = Modifier
                                        .padding(top = 6.dp)
                                        .minimumInteractiveComponentSize()
                                        .testTag("onboarding_remove_custom_doc_$idx")
                                ) {
                                    Icon(
                                        imageVector = AutoDeckKiaNavGlyphs.delete(),
                                        contentDescription = stringResource(R.string.onboarding_cd_remove_doc),
                                        tint = palette.errorCoral,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewStepContent(
    profile: VehicleProfile,
    onJumpToStep: (VehicleOnboardingStep) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val customDocRows = profile.sanitizedCustomDocuments.map { doc ->
        val title = doc.documentName.ifBlank { stringResource(R.string.onboarding_custom_doc_name_label) }
        title to doc.expiryDate
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OemPanelCard(cornerRadius = 18.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.checkCircle(filled = true),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(26.dp)
                )
                Column {
                    Text(
                        text = stringResource(R.string.onboarding_review_heading),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    Text(
                        text = stringResource(R.string.onboarding_review_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }
            }
        }

        ReviewSummaryCard(
            title = stringResource(R.string.onboarding_driver_heading),
            icon = AutoDeckKiaNavGlyphs.person(),
            rows = listOf(
                stringResource(R.string.onboarding_driver_name_label) to profile.driverName
            ),
            editButtonTestTag = "onboarding_review_edit_driver",
            onEditClick = { onJumpToStep(VehicleOnboardingStep.DRIVER) }
        )

        ReviewSummaryCard(
            title = stringResource(R.string.onboarding_vehicle_heading),
            icon = AutoDeckKiaVehicleMediaGlyphs.car(),
            rows = listOf(
                stringResource(R.string.onboarding_manufacturer_label) to profile.manufacturer,
                stringResource(R.string.onboarding_model_label) to profile.model,
                stringResource(R.string.onboarding_variant_label) to profile.variant,
                stringResource(R.string.onboarding_year_label) to profile.manufacturingYear,
                stringResource(R.string.onboarding_colour_label) to profile.vehicleColour,
                stringResource(R.string.onboarding_fuel_type_label) to profile.fuelType.label
            ),
            editButtonTestTag = "onboarding_review_edit_vehicle",
            onEditClick = { onJumpToStep(VehicleOnboardingStep.VEHICLE) }
        )

        ReviewSummaryCard(
            title = stringResource(R.string.onboarding_registration_heading),
            icon = AutoDeckKiaVehicleMediaGlyphs.document(),
            rows = listOf(
                stringResource(R.string.onboarding_reg_number_label) to profile.registrationNumber,
                stringResource(R.string.onboarding_rto_code_label) to profile.rtoRegistrationCode,
                stringResource(R.string.onboarding_rto_city_label) to profile.rtoRegistrationCity,
                stringResource(R.string.onboarding_purchase_date_label) to profile.purchaseDate,
                stringResource(R.string.onboarding_registration_date_label) to profile.registrationDate
            ),
            editButtonTestTag = "onboarding_review_edit_registration",
            onEditClick = { onJumpToStep(VehicleOnboardingStep.REGISTRATION) }
        )

        ReviewSummaryCard(
            title = stringResource(R.string.onboarding_documents_heading),
            icon = AutoDeckKiaVehicleMediaGlyphs.document(),
            rows = listOf(
                stringResource(R.string.onboarding_puc_expiry_label) to profile.pucExpiryDate,
                stringResource(R.string.onboarding_insurance_expiry_label) to profile.insuranceExpiryDate,
                stringResource(R.string.onboarding_rc_info_label) to profile.rcInformation,
                stringResource(R.string.onboarding_rc_reg_expiry_label) to profile.rcRegistrationExpiryDate,
                stringResource(R.string.onboarding_rc_fitness_expiry_label) to profile.rcFitnessExpiryDate
            ) + customDocRows,
            editButtonTestTag = "onboarding_review_edit_documents",
            onEditClick = { onJumpToStep(VehicleOnboardingStep.DOCUMENTS) }
        )
    }
}

@Composable
private fun OnboardingBottomBar(
    currentStep: VehicleOnboardingStep,
    isEditMode: Boolean,
    onBackClick: () -> Unit,
    onSkipOptionalClick: () -> Unit,
    onSaveAndContinueClick: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val isFirstStep = currentStep == VehicleOnboardingStep.DRIVER
    val isLastStep = currentStep == VehicleOnboardingStep.REVIEW

    Surface(
        color = palette.bottomBarSurface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (!isFirstStep || isEditMode) {
                OutlinedButton(
                    onClick = onBackClick,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("onboarding_back_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            if (isFirstStep && isEditMode) R.string.onboarding_btn_cancel
                            else R.string.onboarding_btn_back
                        )
                    )
                }
            } else {
                Spacer(modifier = Modifier.width(8.dp))
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!isLastStep) {
                    TextButton(
                        onClick = onSkipOptionalClick,
                        colors = ButtonDefaults.textButtonColors(contentColor = palette.textSecondary),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("onboarding_skip_button")
                    ) {
                        Text(text = stringResource(R.string.onboarding_btn_skip_optional))
                    }
                }

                Button(
                    onClick = onSaveAndContinueClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag(if (isLastStep) "onboarding_finish_button" else "onboarding_next_button")
                ) {
                    Text(
                        text = stringResource(
                            if (isLastStep) R.string.onboarding_btn_finish_save
                            else R.string.onboarding_btn_save_continue
                        ),
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = if (isLastStep) AutoDeckKiaNavGlyphs.checkCircle(filled = true) else AutoDeckKiaNavGlyphs.arrowForward(),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
