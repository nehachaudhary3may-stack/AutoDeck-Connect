package com.example.ui.welcome

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.LauncherPreferences
import com.example.data.WelcomeVideoSource
import com.example.startup.StartupAnimationStyle
import com.example.startup.StartupBackgroundStyle
import com.example.startup.StartupDriverProfileOps
import com.example.startup.StartupExperienceConfig
import com.example.startup.StartupExperiencePresetOps
import com.example.startup.StartupPreset
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StartupExperienceStudioScreen(
    preferences: LauncherPreferences,
    onBack: () -> Unit,
    onSaveConfig: (
        config: StartupExperienceConfig,
        driverName: String,
        welcomeVoiceEnabled: Boolean,
        safetyReminderEnabled: Boolean,
        safetyReminderVoiceEnabled: Boolean,
        videoSource: WelcomeVideoSource
    ) -> Unit,
    onPreviewFullStartup: (
        config: StartupExperienceConfig,
        driverName: String,
        welcomeVoiceEnabled: Boolean,
        safetyReminderEnabled: Boolean,
        safetyReminderVoiceEnabled: Boolean,
        videoSource: WelcomeVideoSource
    ) -> Unit,
    onPreviewVideoOnly: () -> Unit,
    onImportBackgroundPhoto: (Uri, (String) -> Unit) -> Unit,
    onClearBackgroundPhoto: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenBootManager: (() -> Unit)? = null,
    currentThemeIsDay: Boolean = false
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    var draftConfig by remember(preferences.startupExperienceConfig) {
        mutableStateOf(preferences.startupExperienceConfig)
    }
    var draftDriverName by remember(preferences.driverName) {
        mutableStateOf(preferences.driverName)
    }
    var draftWelcomeVoice by remember(preferences.welcomeAnnouncementEnabled) {
        mutableStateOf(preferences.welcomeAnnouncementEnabled)
    }
    var draftSafetyEnabled by remember(preferences.safetyReminderEnabled) {
        mutableStateOf(preferences.safetyReminderEnabled)
    }
    var draftSafetyVoice by remember(preferences.safetyReminderVoiceEnabled) {
        mutableStateOf(preferences.safetyReminderVoiceEnabled)
    }
    var draftVideoSource by remember(preferences.videoSource, preferences.welcomeVideoEnabled) {
        mutableStateOf(
            if (!preferences.welcomeVideoEnabled) WelcomeVideoSource.NONE else preferences.videoSource
        )
    }

    var replayToken by remember { mutableIntStateOf(0) }
    var editingDayTheme by remember(currentThemeIsDay) { mutableStateOf(currentThemeIsDay) }
    var showSavePresetDialog by remember { mutableStateOf(false) }
    var newPresetName by remember { mutableStateOf("") }
    var pendingDeletePreset by remember { mutableStateOf<StartupPreset?>(null) }

    val previewConfig = remember(draftConfig, editingDayTheme) {
        draftConfig.resolvedForTheme(editingDayTheme)
    }
    val previewBadgeLabel = if (draftConfig.dayNightExperienceEnabled) {
        stringResource(
            if (editingDayTheme) R.string.experience_mode_day_preview
            else R.string.experience_mode_night_preview
        )
    } else {
        null
    }

    val savedVideoEffective = if (!preferences.welcomeVideoEnabled) {
        WelcomeVideoSource.NONE
    } else {
        preferences.videoSource
    }
    val hasUnsavedChanges = draftConfig != preferences.startupExperienceConfig ||
        draftDriverName.trim() != preferences.driverName.trim() ||
        draftWelcomeVoice != preferences.welcomeAnnouncementEnabled ||
        draftSafetyEnabled != preferences.safetyReminderEnabled ||
        draftSafetyVoice != preferences.safetyReminderVoiceEnabled ||
        draftVideoSource != savedVideoEffective

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onImportBackgroundPhoto(uri) { importedPath ->
                draftConfig = draftConfig.copy(
                    backgroundStyle = StartupBackgroundStyle.CUSTOM_PHOTO,
                    customBackgroundPath = importedPath,
                    activePresetId = ""
                )
                replayToken += 1
            }
        }
    }

    BackHandler(onBack = onBack)

    val topInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout)
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .windowInsetsPadding(topInsets)
            .navigationBarsPadding()
            .testTag("startup_studio_screen")
    ) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconButton(
                onClick = {
                    playUiClick()
                    onBack()
                },
                modifier = Modifier.testTag("startup_studio_back_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                    contentDescription = stringResource(R.string.cd_back),
                    tint = palette.textPrimary
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.startup_studio_title),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (hasUnsavedChanges) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = palette.accentContainer.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = stringResource(R.string.startup_studio_unsaved_badge),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.accent,
                                modifier = Modifier
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                                    .testTag("startup_studio_unsaved_badge")
                            )
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.startup_studio_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (onOpenBootManager != null) {
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onOpenBootManager()
                    },
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.accent),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("startup_open_boot_manager_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.power(filled = true),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.boot_manager_open_short), maxLines = 1)
                }
            }

            TextButton(
                onClick = {
                    playUiClick()
                    draftConfig = StartupExperiencePresetOps.resetToDefault(draftConfig.customPresets)
                    draftWelcomeVoice = true
                    draftSafetyEnabled = true
                    draftSafetyVoice = true
                    draftVideoSource = WelcomeVideoSource.BUNDLED_DEFAULT
                    replayToken += 1
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("startup_studio_reset_button")
            ) {
                Text(
                    text = stringResource(R.string.startup_studio_reset),
                    color = palette.textSecondary
                )
            }

            Button(
                onClick = {
                    playUiClick()
                    onSaveConfig(
                        draftConfig,
                        draftDriverName,
                        draftWelcomeVoice,
                        draftSafetyEnabled,
                        draftSafetyVoice,
                        draftVideoSource
                    )
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("startup_studio_save_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.check(),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.startup_studio_save),
                    maxLines = 1
                )
            }
        }

        HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.7f))

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val isWide = maxWidth >= 780.dp

            val leftPaneContent: @Composable () -> Unit = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    StartupStudioPreviewCard(
                        config = previewConfig,
                        driverName = draftDriverName,
                        replayToken = replayToken,
                        onReplayAnimation = {
                            playUiClick()
                            replayToken += 1
                        },
                        onPreviewFullStartup = {
                            playUiClick()
                            onPreviewFullStartup(
                                if (draftConfig.dayNightExperienceEnabled) {
                                    draftConfig.resolvedForTheme(editingDayTheme)
                                        .copy(dayNightExperienceEnabled = false)
                                } else {
                                    draftConfig
                                },
                                draftDriverName,
                                draftWelcomeVoice,
                                draftSafetyEnabled,
                                draftSafetyVoice,
                                draftVideoSource
                            )
                        },
                        onPreviewVideoOnly = {
                            playUiClick()
                            onPreviewVideoOnly()
                        },
                        showVideoPreviewButton = draftVideoSource != WelcomeVideoSource.NONE,
                        previewBadgeLabel = previewBadgeLabel
                    )

                    if (draftConfig.dayNightExperienceEnabled) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    playUiClick()
                                    editingDayTheme = true
                                    replayToken += 1
                                },
                                border = BorderStroke(
                                    if (editingDayTheme) 1.5.dp else 1.dp,
                                    if (editingDayTheme) palette.accent else palette.borderSubtle
                                ),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (editingDayTheme) palette.accentContainer.copy(alpha = 0.55f) else palette.panelTop,
                                    contentColor = if (editingDayTheme) palette.textPrimary else palette.textSecondary
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("experience_preview_day_button")
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaVehicleMediaGlyphs.sun(filled = editingDayTheme),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.experience_mode_day_preview), maxLines = 1)
                            }

                            OutlinedButton(
                                onClick = {
                                    playUiClick()
                                    editingDayTheme = false
                                    replayToken += 1
                                },
                                border = BorderStroke(
                                    if (!editingDayTheme) 1.5.dp else 1.dp,
                                    if (!editingDayTheme) palette.accent else palette.borderSubtle
                                ),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (!editingDayTheme) palette.accentContainer.copy(alpha = 0.55f) else palette.panelTop,
                                    contentColor = if (!editingDayTheme) palette.textPrimary else palette.textSecondary
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("experience_preview_night_button")
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaVehicleMediaGlyphs.moon(filled = !editingDayTheme),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.experience_mode_night_preview), maxLines = 1)
                            }
                        }
                    }

                    // Presets Card
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = palette.panelTop,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(R.string.startup_studio_presets_header),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary
                                )
                                OutlinedButton(
                                    onClick = {
                                        playUiClick()
                                        newPresetName = ""
                                        showSavePresetDialog = true
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.accent),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("startup_studio_new_preset_button")
                                ) {
                                    Icon(
                                        imageVector = AutoDeckKiaNavGlyphs.add(),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(stringResource(R.string.startup_studio_save_as_preset))
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(
                                    items = draftConfig.allPresets(),
                                    key = { it.id }
                                ) { preset ->
                                    StartupStudioPresetCard(
                                        preset = preset,
                                        selected = draftConfig.activePresetId == preset.id,
                                        onApply = {
                                            playUiClick()
                                            val result = StartupExperiencePresetOps.applyPreset(
                                                current = draftConfig,
                                                preset = preset
                                            )
                                            draftConfig = result.config
                                            draftWelcomeVoice = result.welcomeVoiceEnabled
                                            draftSafetyEnabled = result.safetyReminderEnabled
                                            draftSafetyVoice = result.safetyReminderVoiceEnabled
                                            draftVideoSource = result.videoSource
                                            replayToken += 1
                                        },
                                        onDelete = if (!preset.isBuiltIn) {
                                            {
                                                playUiClick()
                                                pendingDeletePreset = preset
                                            }
                                        } else {
                                            null
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Boot Safety Note
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.panelElevated.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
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
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.startup_studio_boot_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                }
            }

            val textFieldColors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = palette.textPrimary,
                unfocusedTextColor = palette.textPrimary,
                cursorColor = palette.accent,
                focusedBorderColor = palette.accent,
                unfocusedBorderColor = palette.borderSubtle,
                focusedContainerColor = palette.panelElevated.copy(alpha = 0.6f),
                unfocusedContainerColor = palette.panelElevated.copy(alpha = 0.35f),
                focusedLabelColor = palette.accent,
                unfocusedLabelColor = palette.textSecondary
            )

            val rightPaneContent: @Composable () -> Unit = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    StartupDriverProfilesCard(
                        config = draftConfig,
                        onSelectProfile = { profileId ->
                            val updated = StartupDriverProfileOps.selectProfile(draftConfig, profileId)
                            draftConfig = updated
                            updated.activeProfile()?.let { profile ->
                                draftDriverName = profile.displayName
                            }
                            replayToken += 1
                        },
                        onUpsertProfile = { profile ->
                            val updated = StartupDriverProfileOps.upsertProfile(draftConfig, profile)
                            draftConfig = updated
                            if (updated.activeDriverProfileId == profile.id) {
                                draftDriverName = profile.displayName
                            }
                            replayToken += 1
                        },
                        onDeleteProfile = { profileId ->
                            draftConfig = StartupDriverProfileOps.deleteProfile(draftConfig, profileId)
                            replayToken += 1
                        }
                    )

                    ExperienceModePlaybackAndTransitionCard(
                        config = draftConfig,
                        onConfigChange = { next ->
                            draftConfig = next
                            replayToken += 1
                        }
                    )

                    ExperienceModeDayNightCard(
                        config = draftConfig,
                        editingDayTheme = editingDayTheme,
                        currentThemeIsDay = currentThemeIsDay,
                        onSelectEditingTheme = { isDay ->
                            editingDayTheme = isDay
                            replayToken += 1
                        },
                        onConfigChange = { next ->
                            draftConfig = next
                            replayToken += 1
                        }
                    )

                    StartupSpeedAndSkipCard(
                        config = draftConfig,
                        onConfigChange = { next ->
                            draftConfig = next
                            replayToken += 1
                        }
                    )

                    // Messages & Driver Name
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = palette.panelTop,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.startup_studio_messages_header),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )

                            OutlinedTextField(
                                value = draftDriverName,
                                onValueChange = { draftDriverName = it.take(40) },
                                label = { Text(stringResource(R.string.startup_studio_driver_name_label)) },
                                singleLine = true,
                                colors = textFieldColors,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("startup_studio_driver_name_input")
                            )

                            OutlinedTextField(
                                value = draftConfig.welcomeMessage,
                                onValueChange = { value ->
                                    draftConfig = draftConfig.copy(
                                        welcomeMessage = value.take(StartupExperienceConfig.MAX_MESSAGE_LENGTH),
                                        activePresetId = ""
                                    )
                                },
                                label = { Text(stringResource(R.string.startup_studio_welcome_msg_label)) },
                                placeholder = { Text(stringResource(R.string.startup_studio_welcome_msg_hint)) },
                                singleLine = true,
                                colors = textFieldColors,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("startup_studio_welcome_msg_input")
                            )

                            OutlinedTextField(
                                value = draftConfig.subtitleMessage,
                                onValueChange = { value ->
                                    draftConfig = draftConfig.copy(
                                        subtitleMessage = value.take(StartupExperienceConfig.MAX_SUBTITLE_LENGTH),
                                        activePresetId = ""
                                    )
                                },
                                label = { Text(stringResource(R.string.startup_studio_subtitle_label)) },
                                placeholder = { Text(StartupExperienceConfig.DEFAULT_SUBTITLE) },
                                singleLine = true,
                                colors = textFieldColors,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("startup_studio_subtitle_input")
                            )
                        }
                    }

                    // Animation & Background
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = palette.panelTop,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.startup_studio_visuals_header),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )

                            Text(
                                text = stringResource(R.string.startup_studio_animation_label),
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.textSecondary
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StartupAnimationStyle.entries.forEach { style ->
                                    StartupStudioOptionChip(
                                        label = style.displayName,
                                        selected = draftConfig.animationStyle == style,
                                        onClick = {
                                            playUiClick()
                                            draftConfig = draftConfig.copy(
                                                animationStyle = style,
                                                activePresetId = ""
                                            )
                                            replayToken += 1
                                        },
                                        testTag = "startup_anim_${style.key}"
                                    )
                                }
                            }

                            HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.6f))

                            Text(
                                text = stringResource(R.string.startup_studio_background_label),
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.textSecondary
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StartupBackgroundStyle.entries.forEach { bg ->
                                    StartupStudioOptionChip(
                                        label = bg.displayName,
                                        selected = draftConfig.backgroundStyle == bg,
                                        onClick = {
                                            playUiClick()
                                            if (bg == StartupBackgroundStyle.CUSTOM_PHOTO &&
                                                draftConfig.customBackgroundPath.isBlank()
                                            ) {
                                                photoPickerLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            } else {
                                                draftConfig = draftConfig.copy(
                                                    backgroundStyle = bg,
                                                    activePresetId = ""
                                                )
                                            }
                                        },
                                        testTag = "startup_bg_${bg.key}"
                                    )
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        playUiClick()
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, palette.borderSubtle),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("startup_studio_pick_photo_button")
                                ) {
                                    Icon(
                                        imageVector = AutoDeckKiaNavGlyphs.image(filled = true),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.startup_studio_pick_photo))
                                }

                                if (draftConfig.customBackgroundPath.isNotBlank()) {
                                    TextButton(
                                        onClick = {
                                            playUiClick()
                                            onClearBackgroundPhoto()
                                            draftConfig = draftConfig.copy(
                                                customBackgroundPath = "",
                                                backgroundStyle = if (
                                                    draftConfig.backgroundStyle == StartupBackgroundStyle.CUSTOM_PHOTO
                                                ) {
                                                    StartupBackgroundStyle.CRETA_MIDNIGHT
                                                } else {
                                                    draftConfig.backgroundStyle
                                                },
                                                activePresetId = ""
                                            )
                                        },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("startup_studio_clear_photo_button")
                                    ) {
                                        Text(
                                            text = stringResource(R.string.startup_studio_clear_photo),
                                            color = palette.textSecondary
                                        )
                                    }
                                }
                            }

                            StartupStudioToggleRow(
                                title = stringResource(R.string.startup_studio_show_hero_title),
                                subtitle = stringResource(R.string.startup_studio_show_hero_desc),
                                checked = draftConfig.showVehicleHero,
                                onCheckedChange = { checked ->
                                    playUiClick()
                                    draftConfig = draftConfig.copy(
                                        showVehicleHero = checked,
                                        activePresetId = ""
                                    )
                                },
                                testTag = "startup_studio_show_hero_toggle"
                            )
                        }
                    }

                    // Stage 2 Video Option
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = palette.panelTop,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.startup_studio_video_header),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                            Text(
                                text = stringResource(R.string.startup_studio_video_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StartupStudioOptionChip(
                                    label = stringResource(R.string.startup_studio_video_bundled),
                                    selected = draftVideoSource == WelcomeVideoSource.BUNDLED_DEFAULT,
                                    onClick = {
                                        playUiClick()
                                        draftVideoSource = WelcomeVideoSource.BUNDLED_DEFAULT
                                    },
                                    testTag = "startup_video_bundled"
                                )
                                StartupStudioOptionChip(
                                    label = stringResource(R.string.startup_studio_video_custom),
                                    selected = draftVideoSource == WelcomeVideoSource.CUSTOM_INTERNAL,
                                    onClick = {
                                        playUiClick()
                                        draftVideoSource = WelcomeVideoSource.CUSTOM_INTERNAL
                                    },
                                    testTag = "startup_video_custom"
                                )
                                StartupStudioOptionChip(
                                    label = stringResource(R.string.startup_studio_video_none),
                                    selected = draftVideoSource == WelcomeVideoSource.NONE,
                                    onClick = {
                                        playUiClick()
                                        draftVideoSource = WelcomeVideoSource.NONE
                                    },
                                    testTag = "startup_video_none"
                                )
                            }
                        }
                    }

                    // Voice & Safety Reminder
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = palette.panelTop,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.startup_studio_voice_safety_header),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )

                            StartupStudioToggleRow(
                                title = stringResource(R.string.settings_welcome_announcement),
                                subtitle = stringResource(R.string.settings_welcome_announcement_desc),
                                checked = draftWelcomeVoice,
                                onCheckedChange = {
                                    playUiClick()
                                    draftWelcomeVoice = it
                                },
                                testTag = "startup_studio_welcome_voice_toggle"
                            )

                            if (draftWelcomeVoice) {
                                OutlinedTextField(
                                    value = draftConfig.welcomeSpeechTemplate,
                                    onValueChange = { value ->
                                        draftConfig = draftConfig.copy(
                                            welcomeSpeechTemplate = value.take(StartupExperienceConfig.MAX_SPEECH_LENGTH),
                                            activePresetId = ""
                                        )
                                    },
                                    label = { Text(stringResource(R.string.startup_studio_speech_label)) },
                                    placeholder = { Text(stringResource(R.string.startup_studio_speech_hint)) },
                                    singleLine = false,
                                    maxLines = 2,
                                    colors = textFieldColors,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 6.dp)
                                        .testTag("startup_studio_speech_input")
                                )
                            }

                            HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.6f))

                            StartupStudioToggleRow(
                                title = stringResource(R.string.settings_safety_reminder),
                                subtitle = stringResource(R.string.settings_safety_reminder_desc),
                                checked = draftSafetyEnabled,
                                onCheckedChange = {
                                    playUiClick()
                                    draftSafetyEnabled = it
                                },
                                testTag = "startup_studio_safety_toggle"
                            )

                            StartupStudioToggleRow(
                                title = stringResource(R.string.settings_safety_reminder_voice),
                                subtitle = stringResource(R.string.settings_safety_reminder_voice_desc),
                                checked = draftSafetyVoice,
                                onCheckedChange = {
                                    playUiClick()
                                    draftSafetyVoice = it
                                },
                                enabled = draftSafetyEnabled,
                                testTag = "startup_studio_safety_voice_toggle"
                            )

                            if (draftSafetyEnabled) {
                                OutlinedTextField(
                                    value = draftConfig.safetyReminderCustomNote,
                                    onValueChange = { value ->
                                        draftConfig = draftConfig.copy(
                                            safetyReminderCustomNote = value.take(StartupExperienceConfig.MAX_SAFETY_NOTE_LENGTH),
                                            activePresetId = ""
                                        )
                                    },
                                    label = { Text(stringResource(R.string.startup_studio_safety_note_label)) },
                                    placeholder = { Text(stringResource(R.string.startup_studio_safety_note_hint)) },
                                    singleLine = true,
                                    colors = textFieldColors,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp)
                                        .testTag("startup_studio_safety_note_input")
                                )
                            }
                        }
                    }
                }
            }

            if (isWide) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(0.47f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                    ) {
                        leftPaneContent()
                    }
                    Box(
                        modifier = Modifier
                            .weight(0.53f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                    ) {
                        rightPaneContent()
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    leftPaneContent()
                    rightPaneContent()
                }
            }
        }
    }

    if (showSavePresetDialog) {
        SaveStartupPresetDialog(
            name = newPresetName,
            onNameChange = { newPresetName = it },
            onConfirm = {
                val updated = StartupExperiencePresetOps.saveAsCustomPreset(
                    current = draftConfig,
                    name = newPresetName,
                    videoSource = draftVideoSource,
                    welcomeVoiceEnabled = draftWelcomeVoice,
                    safetyReminderEnabled = draftSafetyEnabled,
                    safetyReminderVoiceEnabled = draftSafetyVoice
                )
                draftConfig = updated
                onSaveConfig(
                    updated,
                    draftDriverName,
                    draftWelcomeVoice,
                    draftSafetyEnabled,
                    draftSafetyVoice,
                    draftVideoSource
                )
                showSavePresetDialog = false
            },
            onDismiss = { showSavePresetDialog = false }
        )
    }

    pendingDeletePreset?.let { target ->
        DeleteStartupPresetDialog(
            presetName = target.name,
            onConfirm = {
                val updated = StartupExperiencePresetOps.deleteCustomPreset(draftConfig, target.id)
                draftConfig = updated
                onSaveConfig(
                    updated,
                    draftDriverName,
                    draftWelcomeVoice,
                    draftSafetyEnabled,
                    draftSafetyVoice,
                    draftVideoSource
                )
                pendingDeletePreset = null
            },
            onDismiss = { pendingDeletePreset = null }
        )
    }
}
