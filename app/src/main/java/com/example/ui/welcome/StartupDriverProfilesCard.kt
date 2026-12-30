package com.example.ui.welcome

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.startup.StartupAnimationSpeed
import com.example.startup.StartupDriverProfile
import com.example.startup.StartupExperienceConfig
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.theme.LocalAutoDeckTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StartupDriverProfilesCard(
    config: StartupExperienceConfig,
    onSelectProfile: (String) -> Unit,
    onUpsertProfile: (StartupDriverProfile) -> Unit,
    onDeleteProfile: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    var editingProfile by remember { mutableStateOf<StartupDriverProfile?>(null) }
    var showEditorDialog by remember { mutableStateOf(false) }
    var pendingDeleteProfile by remember { mutableStateOf<StartupDriverProfile?>(null) }

    val activeProfile = config.activeProfile()

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.panelTop,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .testTag("startup_profiles_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.startup_profiles_header),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    Text(
                        text = stringResource(R.string.startup_profiles_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                OutlinedButton(
                    onClick = {
                        playUiClick()
                        editingProfile = null
                        showEditorDialog = true
                    },
                    enabled = config.driverProfiles.size < StartupExperienceConfig.MAX_DRIVER_PROFILES,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.accent),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("startup_add_profile_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.add(),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.startup_profiles_add))
                }
            }

            if (config.driverProfiles.isEmpty()) {
                Text(
                    text = stringResource(R.string.startup_profiles_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    modifier = Modifier.testTag("startup_profiles_empty_text")
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    DriverProfileSelectChip(
                        initials = "D",
                        label = stringResource(R.string.startup_profiles_default_chip),
                        role = "",
                        selected = activeProfile == null,
                        onClick = {
                            playUiClick()
                            onSelectProfile("")
                        },
                        testTag = "startup_profile_chip_default"
                    )

                    config.driverProfiles.forEach { profile ->
                        DriverProfileSelectChip(
                            initials = profile.initials,
                            label = profile.displayName,
                            role = profile.roleLabel,
                            selected = config.activeDriverProfileId == profile.id,
                            onClick = {
                                playUiClick()
                                onSelectProfile(profile.id)
                            },
                            testTag = "startup_profile_chip_${profile.id}"
                        )
                    }
                }

                if (activeProfile != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.panelElevated.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (activeProfile.roleLabel.isNotBlank()) {
                                        "${activeProfile.displayName} • ${activeProfile.roleLabel}"
                                    } else {
                                        activeProfile.displayName
                                    },
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = config.resolvedHeadline(activeProfile.displayName),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            IconButton(
                                onClick = {
                                    playUiClick()
                                    editingProfile = activeProfile
                                    showEditorDialog = true
                                },
                                modifier = Modifier.testTag("startup_edit_active_profile_button")
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaNavGlyphs.edit(),
                                    contentDescription = stringResource(R.string.startup_profiles_edit_cd),
                                    tint = palette.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            IconButton(
                                onClick = {
                                    playUiClick()
                                    pendingDeleteProfile = activeProfile
                                },
                                modifier = Modifier.testTag("startup_delete_active_profile_button")
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaNavGlyphs.delete(),
                                    contentDescription = stringResource(R.string.startup_profiles_delete_cd),
                                    tint = palette.errorCoral,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditorDialog) {
        DriverProfileEditorDialog(
            initialProfile = editingProfile,
            onDismiss = { showEditorDialog = false },
            onSave = { saved ->
                onUpsertProfile(saved)
                showEditorDialog = false
            }
        )
    }

    val toDelete = pendingDeleteProfile
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteProfile = null },
            containerColor = palette.panelTop,
            title = {
                Text(
                    text = stringResource(R.string.startup_profile_delete_title),
                    color = palette.textPrimary
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.startup_profile_delete_body, toDelete.displayName),
                    color = palette.textSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        playUiClick()
                        onDeleteProfile(toDelete.id)
                        pendingDeleteProfile = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.errorCoral),
                    modifier = Modifier.testTag("startup_confirm_delete_profile_button")
                ) {
                    Text(stringResource(R.string.startup_studio_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteProfile = null }) {
                    Text(stringResource(R.string.emergency_cancel), color = palette.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun DriverProfileSelectChip(
    initials: String,
    label: String,
    role: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (selected) palette.accentContainer.copy(alpha = 0.85f) else palette.panelElevated.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, if (selected) palette.accent else palette.borderSubtle),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 6.dp, end = 12.dp, top = 6.dp, bottom = 6.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(if (selected) palette.accent else palette.borderSubtle.copy(alpha = 0.7f))
            ) {
                Text(
                    text = initials,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary,
                    maxLines = 1
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = if (selected) palette.accent else palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (role.isNotBlank()) {
                    Text(
                        text = role,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DriverProfileEditorDialog(
    initialProfile: StartupDriverProfile?,
    onDismiss: () -> Unit,
    onSave: (StartupDriverProfile) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    var displayName by remember(initialProfile) { mutableStateOf(initialProfile?.displayName.orEmpty()) }
    var roleLabel by remember(initialProfile) { mutableStateOf(initialProfile?.roleLabel.orEmpty()) }
    var welcomeMessage by remember(initialProfile) { mutableStateOf(initialProfile?.welcomeMessage.orEmpty()) }
    var subtitleMessage by remember(initialProfile) { mutableStateOf(initialProfile?.subtitleMessage.orEmpty()) }
    var speechTemplate by remember(initialProfile) { mutableStateOf(initialProfile?.welcomeSpeechTemplate.orEmpty()) }
    var showNameError by remember { mutableStateOf(false) }

    val roleSuggestions = remember { listOf("Owner", "Family", "Guest") }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = palette.textPrimary,
        unfocusedTextColor = palette.textPrimary,
        cursorColor = palette.accent,
        focusedBorderColor = palette.accent,
        unfocusedBorderColor = palette.borderSubtle,
        focusedLabelColor = palette.accent,
        unfocusedLabelColor = palette.textSecondary
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelTop,
        title = {
            Text(
                text = stringResource(
                    if (initialProfile == null) R.string.startup_profile_editor_title_new
                    else R.string.startup_profile_editor_title_edit
                ),
                color = palette.textPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = displayName,
                    onValueChange = {
                        displayName = it.take(StartupExperienceConfig.MAX_PROFILE_NAME_LENGTH)
                        if (showNameError && displayName.isNotBlank()) showNameError = false
                    },
                    label = { Text(stringResource(R.string.startup_profile_name_label)) },
                    isError = showNameError,
                    supportingText = if (showNameError) {
                        { Text(stringResource(R.string.startup_profile_name_error)) }
                    } else null,
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("startup_profile_name_input")
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    roleSuggestions.forEach { preset ->
                        val active = roleLabel.equals(preset, ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (active) palette.accentContainer else palette.panelElevated,
                            border = BorderStroke(1.dp, if (active) palette.accent else palette.borderSubtle),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    playUiClick()
                                    roleLabel = preset
                                }
                        ) {
                            Text(
                                text = preset,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) palette.accent else palette.textPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = roleLabel,
                    onValueChange = { roleLabel = it.take(24) },
                    label = { Text(stringResource(R.string.startup_profile_role_label)) },
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("startup_profile_role_input")
                )

                OutlinedTextField(
                    value = welcomeMessage,
                    onValueChange = { welcomeMessage = it.take(StartupExperienceConfig.MAX_MESSAGE_LENGTH) },
                    label = { Text(stringResource(R.string.startup_profile_welcome_label)) },
                    placeholder = { Text(stringResource(R.string.startup_profile_welcome_hint)) },
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("startup_profile_welcome_input")
                )

                OutlinedTextField(
                    value = subtitleMessage,
                    onValueChange = { subtitleMessage = it.take(StartupExperienceConfig.MAX_SUBTITLE_LENGTH) },
                    label = { Text(stringResource(R.string.startup_profile_subtitle_label)) },
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("startup_profile_subtitle_input")
                )

                OutlinedTextField(
                    value = speechTemplate,
                    onValueChange = { speechTemplate = it.take(StartupExperienceConfig.MAX_SPEECH_LENGTH) },
                    label = { Text(stringResource(R.string.startup_profile_speech_label)) },
                    placeholder = { Text(stringResource(R.string.startup_profile_speech_hint)) },
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("startup_profile_speech_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedName = displayName.trim()
                    if (trimmedName.isBlank()) {
                        showNameError = true
                    } else {
                        playUiClick()
                        val now = System.currentTimeMillis()
                        onSave(
                            StartupDriverProfile(
                                id = initialProfile?.id ?: "drv_$now",
                                displayName = trimmedName,
                                roleLabel = roleLabel,
                                welcomeMessage = welcomeMessage,
                                subtitleMessage = subtitleMessage,
                                welcomeSpeechTemplate = speechTemplate,
                                createdAtEpochMs = initialProfile?.createdAtEpochMs ?: now
                            ).sanitized()
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                modifier = Modifier.testTag("startup_profile_save_button")
            ) {
                Text(stringResource(R.string.startup_profile_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.emergency_cancel), color = palette.textSecondary)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StartupSpeedAndSkipCard(
    config: StartupExperienceConfig,
    onConfigChange: (StartupExperienceConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.panelTop,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier
            .fillMaxWidth()
            .testTag("startup_speed_skip_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.startup_speed_skip_header),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.startup_skip_enabled_title),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = palette.textPrimary
                    )
                    Text(
                        text = stringResource(R.string.startup_skip_enabled_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(
                    checked = config.skipStartupEnabled,
                    onCheckedChange = { enabled ->
                        playUiClick()
                        onConfigChange(config.copy(skipStartupEnabled = enabled))
                    },
                    colors = SwitchDefaults.colors(checkedTrackColor = palette.accent),
                    modifier = Modifier.testTag("startup_skip_enabled_switch")
                )
            }

            HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.6f))

            Text(
                text = stringResource(R.string.startup_animation_speed_label),
                style = MaterialTheme.typography.labelLarge,
                color = palette.textSecondary
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StartupAnimationSpeed.entries.forEach { speed ->
                    val selected = config.animationSpeed == speed
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) palette.accentContainer else palette.panelElevated.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, if (selected) palette.accent else palette.borderSubtle),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                playUiClick()
                                onConfigChange(config.copy(animationSpeed = speed))
                            }
                            .testTag("startup_speed_${speed.key}")
                    ) {
                        Text(
                            text = "${speed.displayName} (${speed.multiplier}x)",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (selected) palette.accent else palette.textPrimary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            Text(
                text = stringResource(
                    R.string.startup_animation_duration_label,
                    config.effectiveAnimationDurationMs()
                ),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.panelElevated.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, palette.borderSubtle.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.info(),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.startup_no_music_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }
        }
    }
}
