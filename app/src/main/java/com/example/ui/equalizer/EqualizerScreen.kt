package com.example.ui.equalizer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.AudioConflictReason
import com.example.audio.BassModePreset
import com.example.audio.ConcertSpacePreset
import com.example.audio.CustomEqualizerProfile
import com.example.audio.EqBackendKind
import com.example.audio.EqualizerConfig
import com.example.audio.EqualizerDspMath
import com.example.audio.EqualizerUiState
import com.example.audio.SoundPreset
import com.example.system.LocalUiSoundFeedback
import com.example.system.SystemStatusState
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.components.OemPanelCard
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground
import java.util.Locale
import kotlin.math.roundToInt

private enum class EqualizerTab {
    GRAPHIC_EQ,
    CONCERT_3D,
    DEEP_BASS
}

@Composable
fun EqualizerScreen(
    systemStatus: SystemStatusState,
    uiState: EqualizerUiState,
    onScreenVisibilityChanged: (Boolean) -> Unit,
    onBack: () -> Unit,
    onMasterEnabledChange: (Boolean) -> Unit,
    onSelectPreset: (SoundPreset) -> Unit,
    onBandLevelChange: (bandIndex: Int, levelDb: Float) -> Unit,
    onToneChange: (bassDb: Float, midDb: Float, trebleDb: Float) -> Unit,
    onBalanceChange: (Float) -> Unit,
    onFaderChange: (Float) -> Unit = {},
    onLoudnessChange: (enabled: Boolean, percent: Int) -> Unit,
    onConcertModeEnabledChange: (Boolean) -> Unit,
    onSelectConcertSpace: (ConcertSpacePreset) -> Unit,
    onConcertParamsChange: (width: Int, musicClarity: Int, vocalClarity: Int, controlledBass: Int) -> Unit,
    onBassBoostEnabledChange: (Boolean) -> Unit,
    onSelectBassMode: (BassModePreset) -> Unit,
    onBassParamsChange: (intensity: Int, lowFreqFocus: Int) -> Unit,
    onSaveCustomProfile: (String) -> Unit,
    onLoadCustomProfile: (CustomEqualizerProfile) -> Unit,
    onDeleteCustomProfile: (String) -> Unit,
    onResetToDefaults: () -> Unit,
    onRequestVisualizerPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    DisposableEffect(Unit) {
        onScreenVisibilityChanged(true)
        onDispose {
            onScreenVisibilityChanged(false)
        }
    }

    EqualizerScreenContent(
        systemStatus = systemStatus,
        uiState = uiState,
        onBack = onBack,
        onMasterEnabledChange = onMasterEnabledChange,
        onSelectPreset = onSelectPreset,
        onBandLevelChange = onBandLevelChange,
        onToneChange = onToneChange,
        onBalanceChange = onBalanceChange,
        onFaderChange = onFaderChange,
        onLoudnessChange = onLoudnessChange,
        onConcertModeEnabledChange = onConcertModeEnabledChange,
        onSelectConcertSpace = onSelectConcertSpace,
        onConcertParamsChange = onConcertParamsChange,
        onBassBoostEnabledChange = onBassBoostEnabledChange,
        onSelectBassMode = onSelectBassMode,
        onBassParamsChange = onBassParamsChange,
        onSaveCustomProfile = onSaveCustomProfile,
        onLoadCustomProfile = onLoadCustomProfile,
        onDeleteCustomProfile = onDeleteCustomProfile,
        onResetToDefaults = onResetToDefaults,
        onRequestVisualizerPermission = onRequestVisualizerPermission,
        modifier = modifier
    )
}

@Composable
fun EqualizerScreenContent(
    systemStatus: SystemStatusState,
    uiState: EqualizerUiState,
    onBack: () -> Unit,
    onMasterEnabledChange: (Boolean) -> Unit,
    onSelectPreset: (SoundPreset) -> Unit,
    onBandLevelChange: (bandIndex: Int, levelDb: Float) -> Unit,
    onToneChange: (bassDb: Float, midDb: Float, trebleDb: Float) -> Unit,
    onBalanceChange: (Float) -> Unit,
    onFaderChange: (Float) -> Unit = {},
    onLoudnessChange: (enabled: Boolean, percent: Int) -> Unit,
    onConcertModeEnabledChange: (Boolean) -> Unit,
    onSelectConcertSpace: (ConcertSpacePreset) -> Unit,
    onConcertParamsChange: (width: Int, musicClarity: Int, vocalClarity: Int, controlledBass: Int) -> Unit,
    onBassBoostEnabledChange: (Boolean) -> Unit,
    onSelectBassMode: (BassModePreset) -> Unit,
    onBassParamsChange: (intensity: Int, lowFreqFocus: Int) -> Unit,
    onSaveCustomProfile: (String) -> Unit,
    onLoadCustomProfile: (CustomEqualizerProfile) -> Unit,
    onDeleteCustomProfile: (String) -> Unit,
    onResetToDefaults: () -> Unit,
    onRequestVisualizerPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    var activeTab by remember { mutableStateOf(EqualizerTab.GRAPHIC_EQ) }
    var showSaveProfileDialog by remember { mutableStateOf(false) }
    var showSourcesDialog by remember { mutableStateOf(false) }
    var showProfilesDialog by remember { mutableStateOf(false) }

    val config = uiState.config
    val caps = uiState.capabilities

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .testTag("equalizer_screen")
    ) {
        ThemeDecorativeBackground(palette = palette, intensity = 0.72f)
        val isWide = maxWidth >= 720.dp
        val isCompactHeight = maxHeight < 500.dp
        val horizontalPad = if (isWide) 20.dp else 14.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                .navigationBarsPadding()
        ) {
            // Top OEM Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPad, vertical = if (isCompactHeight) 6.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        playUiClick()
                        onBack()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("eq_back_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                        contentDescription = stringResource(R.string.cd_back),
                        tint = palette.iconPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.eq_screen_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = caps.statusDetail.ifBlank { "Offline Android Audio Engine" },
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Audio Profiles Studio Button
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        showProfilesDialog = true
                    },
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.accent),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("eq_open_profiles_dialog_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.equalizer(),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.audio_profiles_button),
                        maxLines = 1
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Reset to Default Button
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onResetToDefaults()
                    },
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("eq_reset_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.restore(),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text = stringResource(R.string.eq_reset_button), maxLines = 1)
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Master ON/OFF Switch
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (config.masterEnabled) "ON" else "OFF",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = if (config.masterEnabled) palette.accent else palette.textSecondary
                    )
                    Switch(
                        checked = config.masterEnabled,
                        onCheckedChange = {
                            playUiClick()
                            onMasterEnabledChange(it)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.onAccent,
                            checkedTrackColor = palette.accent,
                            uncheckedThumbColor = palette.textSecondary,
                            uncheckedTrackColor = palette.buttonSurface
                        ),
                        modifier = Modifier.testTag("eq_master_switch")
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Text(
                    text = systemStatus.formattedTime,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Medium
                    ),
                    color = palette.textPrimary
                )
            }

            OemHorizontalAccentDivider(
                modifier = Modifier.padding(horizontal = horizontalPad)
            )

            // Active Conflict / Driver Restriction Banner (shown honestly whenever active)
            if (uiState.conflictReason != AudioConflictReason.NONE) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalPad, vertical = 6.dp)
                        .testTag("eq_conflict_banner"),
                    shape = RoundedCornerShape(10.dp),
                    color = palette.accentContainer,
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.warning(),
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = uiState.conflictReason.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textPrimary
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPad, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Live Audio Visualizer
                ConcertSpectrumVisualizerCard(
                    bars = uiState.spectrumBars,
                    peaks = uiState.spectrumPeaks,
                    status = uiState.visualizerStatus,
                    antiClippingReductionDb = uiState.antiClippingReductionDb,
                    isMasterEnabled = config.masterEnabled,
                    isCompactHeight = isCompactHeight,
                    onRequestVisualizerPermission = onRequestVisualizerPermission
                )

                // Sound Presets Strip + Save Custom Profile
                SoundPresetsBar(
                    selectedPreset = config.selectedPreset,
                    activeCustomProfileId = config.activeCustomProfileId,
                    customProfiles = uiState.customProfiles,
                    onSelectPreset = {
                        playUiClick()
                        onSelectPreset(it)
                    },
                    onLoadCustomProfile = {
                        playUiClick()
                        onLoadCustomProfile(it)
                    },
                    onDeleteCustomProfile = {
                        playUiClick()
                        onDeleteCustomProfile(it)
                    },
                    onSaveCustomClick = {
                        playUiClick()
                        showSaveProfileDialog = true
                    }
                )

                // Sound Studio 2.0 Playback Source & Routing Strip (USB, Local, Bluetooth, AA, CarPlay)
                SoundStudioSourcesStrip(
                    activeSource = uiState.activePlaybackSource,
                    entries = uiState.sourceRoutingEntries,
                    capabilities = caps,
                    onInspectSources = { showSourcesDialog = true }
                )

                // Section Mode Tabs (Graphic EQ | 3D Concert | Deep Bass)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EqualizerModeTabButton(
                        label = stringResource(R.string.eq_tab_graphic),
                        icon = AutoDeckKiaVehicleMediaGlyphs.equalizer(),
                        selected = activeTab == EqualizerTab.GRAPHIC_EQ,
                        onClick = {
                            playUiClick()
                            activeTab = EqualizerTab.GRAPHIC_EQ
                        },
                        testTag = "eq_tab_graphic",
                        modifier = Modifier.weight(1f)
                    )
                    EqualizerModeTabButton(
                        label = stringResource(R.string.eq_tab_concert),
                        icon = AutoDeckKiaVehicleMediaGlyphs.headphones(filled = false),
                        selected = activeTab == EqualizerTab.CONCERT_3D,
                        badge = if (config.concertModeEnabled) "ON" else null,
                        onClick = {
                            playUiClick()
                            activeTab = EqualizerTab.CONCERT_3D
                        },
                        testTag = "eq_tab_concert",
                        modifier = Modifier.weight(1f)
                    )
                    EqualizerModeTabButton(
                        label = stringResource(R.string.eq_tab_bass),
                        icon = AutoDeckKiaVehicleMediaGlyphs.speaker(),
                        selected = activeTab == EqualizerTab.DEEP_BASS,
                        badge = if (config.bassBoostEnabled) "ON" else null,
                        onClick = {
                            playUiClick()
                            activeTab = EqualizerTab.DEEP_BASS
                        },
                        testTag = "eq_tab_bass",
                        modifier = Modifier.weight(1f)
                    )
                }

                // Main Tab Content Area
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    when (activeTab) {
                        EqualizerTab.GRAPHIC_EQ -> GraphicEqTabContent(
                            uiState = uiState,
                            isWide = isWide,
                            onBandLevelChange = onBandLevelChange,
                            onToneChange = onToneChange,
                            onBalanceChange = onBalanceChange,
                            onFaderChange = onFaderChange,
                            onLoudnessChange = onLoudnessChange
                        )
                        EqualizerTab.CONCERT_3D -> ConcertSoundTabContent(
                            uiState = uiState,
                            isWide = isWide,
                            onConcertModeEnabledChange = onConcertModeEnabledChange,
                            onSelectConcertSpace = onSelectConcertSpace,
                            onConcertParamsChange = onConcertParamsChange
                        )
                        EqualizerTab.DEEP_BASS -> DeepBassTabContent(
                            uiState = uiState,
                            isWide = isWide,
                            onBassBoostEnabledChange = onBassBoostEnabledChange,
                            onSelectBassMode = onSelectBassMode,
                            onBassParamsChange = onBassParamsChange
                        )
                    }
                }
            }
        }

        if (showSaveProfileDialog) {
            SaveCustomProfileDialog(
                initialName = "My Sound ${uiState.customProfiles.size + 1}",
                onDismiss = { showSaveProfileDialog = false },
                onSave = { name ->
                    showSaveProfileDialog = false
                    onSaveCustomProfile(name)
                }
            )
        }

        if (showSourcesDialog) {
            SoundStudioSourceRoutingDialog(
                entries = uiState.sourceRoutingEntries,
                activeSource = uiState.activePlaybackSource,
                capabilities = caps,
                onDismiss = { showSourcesDialog = false }
            )
        }

        if (showProfilesDialog) {
            AudioProfilesManagerDialog(
                uiState = uiState,
                onSelectPreset = onSelectPreset,
                onLoadCustomProfile = onLoadCustomProfile,
                onDeleteCustomProfile = onDeleteCustomProfile,
                onSaveCustomClick = { showSaveProfileDialog = true },
                onResetToDefaults = onResetToDefaults,
                onDismiss = { showProfilesDialog = false }
            )
        }
    }
}

@Composable
private fun SoundPresetsBar(
    selectedPreset: SoundPreset,
    activeCustomProfileId: String,
    customProfiles: List<CustomEqualizerProfile>,
    onSelectPreset: (SoundPreset) -> Unit,
    onLoadCustomProfile: (CustomEqualizerProfile) -> Unit,
    onDeleteCustomProfile: (String) -> Unit,
    onSaveCustomClick: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SoundPreset.entries.forEach { preset ->
            val isSelected = selectedPreset == preset && activeCustomProfileId.isBlank()
            FilterChip(
                selected = isSelected,
                onClick = { onSelectPreset(preset) },
                label = {
                    Text(
                        text = preset.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = palette.buttonSurface,
                    labelColor = palette.textSecondary,
                    selectedContainerColor = palette.accent,
                    selectedLabelColor = palette.onAccent
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isSelected,
                    borderColor = palette.borderSubtle,
                    selectedBorderColor = palette.accent
                ),
                modifier = Modifier.testTag("eq_preset_${preset.key}")
            )
        }

        customProfiles.forEach { profile ->
            val isSelected = selectedPreset == SoundPreset.CUSTOM && activeCustomProfileId == profile.id
            FilterChip(
                selected = isSelected,
                onClick = { onLoadCustomProfile(profile) },
                label = {
                    Text(
                        text = profile.name,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                },
                trailingIcon = {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.close(),
                        contentDescription = "Delete ${profile.name}",
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(16.dp)
                            .clickable { onDeleteCustomProfile(profile.id) }
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = palette.panelElevated,
                    labelColor = palette.textPrimary,
                    selectedContainerColor = palette.accent,
                    selectedLabelColor = palette.onAccent
                ),
                modifier = Modifier.testTag("eq_custom_profile_${profile.id}")
            )
        }

        OutlinedButton(
            onClick = onSaveCustomClick,
            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.accent),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier.testTag("eq_save_custom_button")
        ) {
            Icon(
                imageVector = AutoDeckKiaNavGlyphs.add(),
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = stringResource(R.string.eq_save_custom), maxLines = 1)
        }
    }
}

@Composable
private fun EqualizerModeTabButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    badge: String? = null,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        modifier = modifier
            .height(44.dp)
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) palette.accentContainer else palette.panelElevated.copy(alpha = 0.80f),
        border = BorderStroke(
            width = if (selected) 1.4.dp else 1.dp,
            color = if (selected) palette.accent else palette.borderSubtle
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) palette.accent else palette.textSecondary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (selected) palette.textPrimary else palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (badge != null) {
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = palette.accent
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                        color = palette.onAccent,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun GraphicEqTabContent(
    uiState: EqualizerUiState,
    isWide: Boolean,
    onBandLevelChange: (Int, Float) -> Unit,
    onToneChange: (Float, Float, Float) -> Unit,
    onBalanceChange: (Float) -> Unit,
    onFaderChange: (Float) -> Unit = {},
    onLoudnessChange: (Boolean, Int) -> Unit
) {
    val config = uiState.config
    val caps = uiState.capabilities
    val eqSupported = caps.eqBackend != EqBackendKind.UNAVAILABLE
    val bandsEnabled = config.masterEnabled && eqSupported

    val graphicCard: @Composable (Modifier) -> Unit = { mod ->
        OemPanelCard(
            modifier = mod.testTag("eq_graphic_panel"),
            cornerRadius = 16.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when (caps.eqBackend) {
                            EqBackendKind.DYNAMICS_PROCESSING_10_BAND -> "10-Band Graphic Equalizer"
                            EqBackendKind.LEGACY_EQUALIZER -> "${caps.supportedBandCount}-Band Hardware Equalizer"
                            EqBackendKind.UNAVAILABLE -> "Graphic Equalizer (Unavailable)"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = LocalAutoDeckTheme.current.textPrimary
                    )
                    Text(
                        text = "${caps.minBandDb.roundToInt()} to +${caps.maxBandDb.roundToInt()} dB",
                        style = MaterialTheme.typography.labelSmall,
                        color = LocalAutoDeckTheme.current.textSecondary
                    )
                }

                if (!eqSupported && caps.probed) {
                    UnavailableEffectNotice(
                        message = stringResource(R.string.eq_graphic_unavailable),
                        modifier = Modifier.testTag("eq_graphic_unavailable_notice")
                    )
                }

                val displayBands = if (caps.eqBackend == EqBackendKind.LEGACY_EQUALIZER &&
                    caps.supportedBandCount in 1..9
                ) {
                    caps.supportedBandCount
                } else {
                    10
                }
                val normalizedTen = EqualizerDspMath.normalizeTenBands(config.bandLevelsDb)

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
                ) {
                    for (i in 0 until displayBands) {
                        val freqLabel = if (displayBands == 10) {
                            EqualizerConfig.CANONICAL_LABELS[i]
                        } else {
                            EqualizerDspMath.formatFrequencyLabel(
                                caps.bandCenterFrequenciesHz.getOrElse(i) { EqualizerConfig.CANONICAL_FREQUENCIES_HZ[i] }
                            )
                        }
                        val canonicalIdx = if (displayBands == 10) {
                            i
                        } else {
                            ((i.toFloat() / (displayBands - 1).coerceAtLeast(1)) * 9f).roundToInt().coerceIn(0, 9)
                        }
                        VerticalEqBandFader(
                            frequencyLabel = freqLabel,
                            valueDb = normalizedTen[canonicalIdx],
                            minDb = caps.minBandDb,
                            maxDb = caps.maxBandDb,
                            enabled = bandsEnabled,
                            onValueChange = { db -> onBandLevelChange(canonicalIdx, db) },
                            bandIndex = i,
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(52.dp)
                        )
                    }
                }
            }
        }
    }

    val toneCard: @Composable (Modifier) -> Unit = { mod ->
        OemPanelCard(
            modifier = mod.testTag("eq_tone_panel"),
            cornerRadius = 16.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.eq_tone_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = LocalAutoDeckTheme.current.textPrimary
                )

                LabeledAudioSlider(
                    label = stringResource(R.string.eq_bass_tone),
                    valueLabel = formatDb(config.bassToneDb),
                    value = config.bassToneDb,
                    valueRange = -6f..6f,
                    enabled = bandsEnabled,
                    onValueChange = { onToneChange(snapHalf(it), config.midToneDb, config.trebleToneDb) },
                    testTag = "eq_bass_tone_slider"
                )
                LabeledAudioSlider(
                    label = stringResource(R.string.eq_mid_tone),
                    valueLabel = formatDb(config.midToneDb),
                    value = config.midToneDb,
                    valueRange = -6f..6f,
                    enabled = bandsEnabled,
                    onValueChange = { onToneChange(config.bassToneDb, snapHalf(it), config.trebleToneDb) },
                    testTag = "eq_mid_tone_slider"
                )
                LabeledAudioSlider(
                    label = stringResource(R.string.eq_treble_tone),
                    valueLabel = formatDb(config.trebleToneDb),
                    value = config.trebleToneDb,
                    valueRange = -6f..6f,
                    enabled = bandsEnabled,
                    onValueChange = { onToneChange(config.bassToneDb, config.midToneDb, snapHalf(it)) },
                    testTag = "eq_treble_tone_slider"
                )

                // L/R Stereo Balance (only active when DynamicsProcessing supports per-channel gain)
                if (caps.supportsBalance) {
                    val balLabel = when {
                        config.balance < -0.05f -> "L ${(-config.balance * 100).roundToInt()}%"
                        config.balance > 0.05f -> "R ${(config.balance * 100).roundToInt()}%"
                        else -> "Center"
                    }
                    LabeledAudioSlider(
                        label = stringResource(R.string.eq_balance_label),
                        valueLabel = balLabel,
                        value = config.balance,
                        valueRange = -1f..1f,
                        enabled = config.masterEnabled,
                        onValueChange = { onBalanceChange((it * 20f).roundToInt() / 20f) },
                        testTag = "eq_balance_slider"
                    )
                } else {
                    UnavailableEffectNotice(
                        message = stringResource(R.string.eq_balance_unavailable),
                        modifier = Modifier.testTag("eq_balance_unavailable")
                    )
                }

                // Front / Rear Fader (multi-channel only; honest MCU disclosure on 2-channel stereo)
                if (caps.supportsFader) {
                    val faderLabel = when {
                        config.fader < -0.05f -> "${stringResource(R.string.eq_fader_front)} ${(-config.fader * 100).roundToInt()}%"
                        config.fader > 0.05f -> "${stringResource(R.string.eq_fader_rear)} ${(config.fader * 100).roundToInt()}%"
                        else -> stringResource(R.string.eq_fader_center)
                    }
                    LabeledAudioSlider(
                        label = stringResource(R.string.eq_fader_title),
                        valueLabel = faderLabel,
                        value = config.fader,
                        valueRange = -1f..1f,
                        enabled = config.masterEnabled,
                        onValueChange = { onFaderChange((it * 20f).roundToInt() / 20f) },
                        testTag = "eq_fader_slider"
                    )
                } else {
                    UnavailableEffectNotice(
                        message = stringResource(R.string.eq_fader_mcu_note, caps.outputChannelCount),
                        modifier = Modifier.testTag("eq_fader_mcu_notice")
                    )
                }

                // Loudness Enhancement (only active if supported, safely capped at +6 dB)
                if (caps.supportsLoudnessEnhancer) {
                    val palette = LocalAutoDeckTheme.current
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.eq_loudness_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textPrimary
                        )
                        Switch(
                            checked = config.loudnessEnabled,
                            enabled = config.masterEnabled,
                            onCheckedChange = { onLoudnessChange(it, config.loudnessPercent) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = palette.onAccent,
                                checkedTrackColor = palette.accent
                            ),
                            modifier = Modifier.testTag("eq_loudness_switch")
                        )
                    }
                    if (config.loudnessEnabled) {
                        val gainDb = (EqualizerDspMath.computeSafeLoudnessGainMb(config.copy(masterEnabled = true)) / 100f)
                        LabeledAudioSlider(
                            label = "Safe Gain",
                            valueLabel = String.format(Locale.US, "+%.1f dB", gainDb),
                            value = config.loudnessPercent.toFloat(),
                            valueRange = 0f..100f,
                            enabled = config.masterEnabled,
                            onValueChange = { onLoudnessChange(true, it.roundToInt()) },
                            testTag = "eq_loudness_slider"
                        )
                        Text(
                            text = stringResource(R.string.eq_loudness_safe_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                } else {
                    UnavailableEffectNotice(
                        message = stringResource(R.string.eq_loudness_unavailable),
                        modifier = Modifier.testTag("eq_loudness_unavailable")
                    )
                }
            }
        }
    }

    if (isWide) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            graphicCard(Modifier.weight(1.35f).fillMaxHeight())
            toneCard(Modifier.weight(0.95f).fillMaxHeight())
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            graphicCard(Modifier.fillMaxWidth().height(230.dp))
            toneCard(Modifier.fillMaxWidth().height(340.dp))
        }
    }
}

@Composable
private fun ConcertSoundTabContent(
    uiState: EqualizerUiState,
    isWide: Boolean,
    onConcertModeEnabledChange: (Boolean) -> Unit,
    onSelectConcertSpace: (ConcertSpacePreset) -> Unit,
    onConcertParamsChange: (Int, Int, Int, Int) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val config = uiState.config
    val caps = uiState.capabilities
    val controlsEnabled = config.masterEnabled && config.concertModeEnabled

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OemPanelCard(
            modifier = Modifier.fillMaxWidth().testTag("eq_concert_panel"),
            cornerRadius = 16.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.eq_concert_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = stringResource(R.string.eq_concert_stereo_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = config.concertModeEnabled,
                        onCheckedChange = {
                            playUiClick()
                            onConcertModeEnabledChange(it)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.onAccent,
                            checkedTrackColor = palette.accent
                        ),
                        modifier = Modifier.testTag("eq_concert_switch")
                    )
                }

                // 4 Acoustic Space Presets (Concert Hall, Studio, Cinema, Live Stage)
                Text(
                    text = stringResource(R.string.eq_concert_space_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textPrimary
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ConcertSpacePreset.entries.forEach { space ->
                        val selected = config.concertSpace == space
                        Surface(
                            modifier = Modifier
                                .width(if (isWide) 185.dp else 155.dp)
                                .clickable(enabled = config.concertModeEnabled) {
                                    playUiClick()
                                    onSelectConcertSpace(space)
                                }
                                .testTag("eq_concert_space_${space.key}"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected && config.concertModeEnabled) {
                                palette.accentContainer
                            } else {
                                palette.buttonSurface
                            },
                            border = BorderStroke(
                                width = if (selected && config.concertModeEnabled) 1.4.dp else 1.dp,
                                color = if (selected && config.concertModeEnabled) palette.accent else palette.borderSubtle
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = space.displayName,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (selected && config.concertModeEnabled) palette.accent else palette.textPrimary,
                                    maxLines = 1
                                )
                                Text(
                                    text = space.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                    maxLines = 2
                                )
                            }
                        }
                    }
                }

                if (!caps.supportsReverb) {
                    UnavailableEffectNotice(
                        message = stringResource(R.string.eq_concert_reverb_unavailable)
                    )
                }

                if (caps.supportsVirtualizer) {
                    LabeledAudioSlider(
                        label = stringResource(R.string.eq_concert_width_label),
                        valueLabel = "${config.soundstageWidthPercent}%",
                        value = config.soundstageWidthPercent.toFloat(),
                        valueRange = 0f..100f,
                        enabled = controlsEnabled,
                        onValueChange = {
                            onConcertParamsChange(
                                it.roundToInt(),
                                config.musicClarityPercent,
                                config.vocalClarityPercent,
                                config.controlledBassPercent
                            )
                        },
                        testTag = "eq_soundstage_width_slider"
                    )
                } else {
                    UnavailableEffectNotice(
                        message = stringResource(R.string.eq_concert_width_unavailable),
                        modifier = Modifier.testTag("eq_virtualizer_unavailable")
                    )
                }

                LabeledAudioSlider(
                    label = stringResource(R.string.eq_concert_music_clarity),
                    valueLabel = "${config.musicClarityPercent}%",
                    value = config.musicClarityPercent.toFloat(),
                    valueRange = 0f..100f,
                    enabled = controlsEnabled && caps.eqBackend != EqBackendKind.UNAVAILABLE,
                    onValueChange = {
                        onConcertParamsChange(
                            config.soundstageWidthPercent,
                            it.roundToInt(),
                            config.vocalClarityPercent,
                            config.controlledBassPercent
                        )
                    },
                    testTag = "eq_music_clarity_slider"
                )
                LabeledAudioSlider(
                    label = stringResource(R.string.eq_concert_vocal_clarity),
                    valueLabel = "${config.vocalClarityPercent}%",
                    value = config.vocalClarityPercent.toFloat(),
                    valueRange = 0f..100f,
                    enabled = controlsEnabled && caps.eqBackend != EqBackendKind.UNAVAILABLE,
                    onValueChange = {
                        onConcertParamsChange(
                            config.soundstageWidthPercent,
                            config.musicClarityPercent,
                            it.roundToInt(),
                            config.controlledBassPercent
                        )
                    },
                    testTag = "eq_vocal_clarity_slider"
                )
                LabeledAudioSlider(
                    label = stringResource(R.string.eq_concert_controlled_bass),
                    valueLabel = "${config.controlledBassPercent}%",
                    value = config.controlledBassPercent.toFloat(),
                    valueRange = 0f..100f,
                    enabled = controlsEnabled && (caps.eqBackend != EqBackendKind.UNAVAILABLE || caps.supportsBassBoost),
                    onValueChange = {
                        onConcertParamsChange(
                            config.soundstageWidthPercent,
                            config.musicClarityPercent,
                            config.vocalClarityPercent,
                            it.roundToInt()
                        )
                    },
                    testTag = "eq_controlled_bass_slider"
                )
            }
        }

        HardwareCapabilitiesCard(capabilities = caps)
    }
}

@Composable
private fun DeepBassTabContent(
    uiState: EqualizerUiState,
    isWide: Boolean,
    onBassBoostEnabledChange: (Boolean) -> Unit,
    onSelectBassMode: (BassModePreset) -> Unit,
    onBassParamsChange: (Int, Int) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val config = uiState.config
    val caps = uiState.capabilities
    val controlsEnabled = config.masterEnabled && config.bassBoostEnabled

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OemPanelCard(
            modifier = Modifier.fillMaxWidth().testTag("eq_bass_panel"),
            cornerRadius = 16.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.eq_bass_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = stringResource(R.string.eq_bass_safety_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Switch(
                        checked = config.bassBoostEnabled,
                        onCheckedChange = {
                            playUiClick()
                            onBassBoostEnabledChange(it)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.onAccent,
                            checkedTrackColor = palette.accent
                        ),
                        modifier = Modifier.testTag("eq_bass_switch")
                    )
                }

                Text(
                    text = stringResource(R.string.eq_bass_mode_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textPrimary
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BassModePreset.entries.forEach { mode ->
                        val selected = config.bassMode == mode
                        Surface(
                            modifier = Modifier
                                .width(if (isWide) 210.dp else 170.dp)
                                .clickable(enabled = config.bassBoostEnabled) {
                                    playUiClick()
                                    onSelectBassMode(mode)
                                }
                                .testTag("eq_bass_mode_${mode.key}"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected && config.bassBoostEnabled) {
                                palette.accentContainer
                            } else {
                                palette.buttonSurface
                            },
                            border = BorderStroke(
                                width = if (selected && config.bassBoostEnabled) 1.4.dp else 1.dp,
                                color = if (selected && config.bassBoostEnabled) palette.accent else palette.borderSubtle
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = mode.displayName,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (selected && config.bassBoostEnabled) palette.accent else palette.textPrimary,
                                    maxLines = 1
                                )
                                Text(
                                    text = mode.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                    maxLines = 2
                                )
                            }
                        }
                    }
                }

                if (!caps.supportsBassBoost) {
                    UnavailableEffectNotice(
                        message = stringResource(R.string.eq_bass_hw_unavailable),
                        modifier = Modifier.testTag("eq_bass_hw_unavailable")
                    )
                }

                LabeledAudioSlider(
                    label = stringResource(R.string.eq_bass_intensity_label),
                    valueLabel = "${config.bassIntensityPercent}%",
                    value = config.bassIntensityPercent.toFloat(),
                    valueRange = 0f..100f,
                    enabled = controlsEnabled && (caps.supportsBassBoost || caps.eqBackend != EqBackendKind.UNAVAILABLE),
                    onValueChange = { onBassParamsChange(it.roundToInt(), config.lowFrequencyControlPercent) },
                    testTag = "eq_bass_intensity_slider"
                )

                LabeledAudioSlider(
                    label = stringResource(R.string.eq_bass_low_freq_label),
                    valueLabel = if (config.lowFrequencyControlPercent >= 60) {
                        stringResource(R.string.eq_bass_low_freq_sub)
                    } else {
                        stringResource(R.string.eq_bass_low_freq_punch)
                    },
                    value = config.lowFrequencyControlPercent.toFloat(),
                    valueRange = 0f..100f,
                    enabled = controlsEnabled && caps.eqBackend != EqBackendKind.UNAVAILABLE,
                    onValueChange = { onBassParamsChange(config.bassIntensityPercent, it.roundToInt()) },
                    testTag = "eq_low_freq_control_slider"
                )
            }
        }

        HardwareCapabilitiesCard(capabilities = caps)
    }
}

private fun formatDb(value: Float): String {
    val snapped = snapHalf(value)
    return if (snapped > 0f) String.format(Locale.US, "+%.1f dB", snapped)
    else String.format(Locale.US, "%.1f dB", snapped)
}

private fun snapHalf(value: Float): Float = (value * 2f).roundToInt() / 2f
