package com.example.ui.voice

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.startup.VoiceGenderHint
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground
import com.example.voice.InstalledTtsVoiceOption
import com.example.voice.TtsEngineSnapshot
import com.example.voice.VoiceFeedbackStudioConfig
import com.example.voice.VoiceGenderFilter

@Composable
fun VoiceFeedbackStudioRoute(
    config: VoiceFeedbackStudioConfig,
    ttsSnapshot: TtsEngineSnapshot,
    speechEnabled: Boolean,
    welcomeAnnouncementEnabled: Boolean,
    volumePercent: Int,
    driverName: String,
    hideSensitiveNotifications: Boolean,
    onConfigChange: (VoiceFeedbackStudioConfig) -> Unit,
    onSpeechEnabledChange: (Boolean) -> Unit,
    onWelcomeEnabledChange: (Boolean) -> Unit,
    onVolumePercentChange: (Int) -> Unit,
    onPreviewText: (String) -> Unit,
    onStopPreview: () -> Unit,
    onRefreshVoices: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        onRefreshVoices()
    }

    val openSystemTtsSettings = remember(context) {
        {
            runCatching {
                val intent = Intent("com.android.settings.TTS_SETTINGS").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }.onFailure {
                runCatching {
                    val fallback = Intent(android.provider.Settings.ACTION_SETTINGS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(fallback)
                }
            }
            Unit
        }
    }

    VoiceFeedbackStudioScreenContent(
        config = config,
        ttsSnapshot = ttsSnapshot,
        speechEnabled = speechEnabled,
        welcomeAnnouncementEnabled = welcomeAnnouncementEnabled,
        volumePercent = volumePercent,
        driverName = driverName,
        hideSensitiveNotifications = hideSensitiveNotifications,
        onConfigChange = onConfigChange,
        onSpeechEnabledChange = onSpeechEnabledChange,
        onWelcomeEnabledChange = onWelcomeEnabledChange,
        onVolumePercentChange = onVolumePercentChange,
        onPreviewText = onPreviewText,
        onStopPreview = onStopPreview,
        onRefreshVoices = onRefreshVoices,
        onOpenSystemTtsSettings = openSystemTtsSettings,
        onBack = onBack,
        modifier = modifier
    )
}

@Composable
fun VoiceFeedbackStudioScreenContent(
    config: VoiceFeedbackStudioConfig,
    ttsSnapshot: TtsEngineSnapshot,
    speechEnabled: Boolean,
    welcomeAnnouncementEnabled: Boolean,
    volumePercent: Int,
    driverName: String,
    hideSensitiveNotifications: Boolean,
    onConfigChange: (VoiceFeedbackStudioConfig) -> Unit,
    onSpeechEnabledChange: (Boolean) -> Unit,
    onWelcomeEnabledChange: (Boolean) -> Unit,
    onVolumePercentChange: (Int) -> Unit,
    onPreviewText: (String) -> Unit,
    onStopPreview: () -> Unit,
    onRefreshVoices: () -> Unit,
    onOpenSystemTtsSettings: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val samplePreviewText = stringResource(R.string.voice_response_preview_sample)

    BackHandler { onBack() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom))
            )
            .testTag("voice_feedback_studio_screen")
    ) {
        ThemeDecorativeBackground(palette = palette)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                .navigationBarsPadding()
        ) {
            VoiceStudioHeaderBar(
                activeVoiceLabel = ttsSnapshot.activeVoiceLabel,
                isSpeaking = ttsSnapshot.isSpeaking,
                onStopPreview = { playUiClick(); onStopPreview() },
                onRefresh = { playUiClick(); onRefreshVoices() },
                onBack = { playUiClick(); onBack() }
            )
            OemHorizontalAccentDivider()

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                if (maxWidth >= 780.dp) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(0.46f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            TtsEngineStatusCard(
                                snapshot = ttsSnapshot,
                                onOpenSystemTtsSettings = { playUiClick(); onOpenSystemTtsSettings() }
                            )
                            SpeechControlsCard(
                                config = config,
                                speechEnabled = speechEnabled,
                                welcomeAnnouncementEnabled = welcomeAnnouncementEnabled,
                                volumePercent = volumePercent,
                                mediaStreamVolume = ttsSnapshot.mediaStreamVolume,
                                mediaStreamMaxVolume = ttsSnapshot.mediaStreamMaxVolume,
                                onSpeechEnabledChange = onSpeechEnabledChange,
                                onWelcomeEnabledChange = onWelcomeEnabledChange,
                                onVolumePercentChange = onVolumePercentChange,
                                onConfigChange = onConfigChange,
                                onPreviewSample = { onPreviewText(samplePreviewText) }
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(0.54f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            InstalledVoicesCard(
                                config = config,
                                snapshot = ttsSnapshot,
                                onConfigChange = { playUiClick(); onConfigChange(it) },
                                onPreviewVoice = {
                                    playUiClick()
                                    onConfigChange(it)
                                    onPreviewText(samplePreviewText)
                                },
                                onOpenSystemTtsSettings = { playUiClick(); onOpenSystemTtsSettings() }
                            )
                            CustomMessagesCard(
                                config = config,
                                driverName = driverName,
                                hideSensitiveNotifications = hideSensitiveNotifications,
                                onConfigChange = onConfigChange,
                                onPreviewText = { playUiClick(); onPreviewText(it) },
                                onResetMessages = {
                                    playUiClick()
                                    onConfigChange(
                                        config.copy(
                                            greetingTemplate = VoiceFeedbackStudioConfig.DEFAULT_GREETING_TEMPLATE,
                                            confirmationTemplate = VoiceFeedbackStudioConfig.DEFAULT_CONFIRMATION_TEMPLATE,
                                            notificationTemplate = VoiceFeedbackStudioConfig.DEFAULT_NOTIFICATION_TEMPLATE
                                        )
                                    )
                                }
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item(key = "status") {
                            TtsEngineStatusCard(
                                snapshot = ttsSnapshot,
                                onOpenSystemTtsSettings = { playUiClick(); onOpenSystemTtsSettings() }
                            )
                        }
                        item(key = "controls") {
                            SpeechControlsCard(
                                config = config,
                                speechEnabled = speechEnabled,
                                welcomeAnnouncementEnabled = welcomeAnnouncementEnabled,
                                volumePercent = volumePercent,
                                mediaStreamVolume = ttsSnapshot.mediaStreamVolume,
                                mediaStreamMaxVolume = ttsSnapshot.mediaStreamMaxVolume,
                                onSpeechEnabledChange = onSpeechEnabledChange,
                                onWelcomeEnabledChange = onWelcomeEnabledChange,
                                onVolumePercentChange = onVolumePercentChange,
                                onConfigChange = onConfigChange,
                                onPreviewSample = { onPreviewText(samplePreviewText) }
                            )
                        }
                        item(key = "voices") {
                            InstalledVoicesCard(
                                config = config,
                                snapshot = ttsSnapshot,
                                onConfigChange = { playUiClick(); onConfigChange(it) },
                                onPreviewVoice = {
                                    playUiClick()
                                    onConfigChange(it)
                                    onPreviewText(samplePreviewText)
                                },
                                onOpenSystemTtsSettings = { playUiClick(); onOpenSystemTtsSettings() }
                            )
                        }
                        item(key = "messages") {
                            CustomMessagesCard(
                                config = config,
                                driverName = driverName,
                                hideSensitiveNotifications = hideSensitiveNotifications,
                                onConfigChange = onConfigChange,
                                onPreviewText = { playUiClick(); onPreviewText(it) },
                                onResetMessages = {
                                    playUiClick()
                                    onConfigChange(
                                        config.copy(
                                            greetingTemplate = VoiceFeedbackStudioConfig.DEFAULT_GREETING_TEMPLATE,
                                            confirmationTemplate = VoiceFeedbackStudioConfig.DEFAULT_CONFIRMATION_TEMPLATE,
                                            notificationTemplate = VoiceFeedbackStudioConfig.DEFAULT_NOTIFICATION_TEMPLATE
                                        )
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceStudioHeaderBar(
    activeVoiceLabel: String,
    isSpeaking: Boolean,
    onStopPreview: () -> Unit,
    onRefresh: () -> Unit,
    onBack: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("voice_studio_back_button")
        ) {
            Icon(
                imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                contentDescription = stringResource(R.string.cd_back),
                tint = palette.textPrimary
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.voice_studio_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = activeVoiceLabel,
                style = MaterialTheme.typography.bodySmall,
                color = palette.accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (isSpeaking) {
            OutlinedButton(
                onClick = onStopPreview,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("voice_studio_stop_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.close(),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.voice_studio_stop))
            }
        }

        IconButton(
            onClick = onRefresh,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("voice_studio_refresh_button")
        ) {
            Icon(
                imageVector = AutoDeckKiaNavGlyphs.refresh(),
                contentDescription = stringResource(R.string.voice_studio_refresh_cd),
                tint = palette.textPrimary
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InstalledVoicesCard(
    config: VoiceFeedbackStudioConfig,
    snapshot: TtsEngineSnapshot,
    onConfigChange: (VoiceFeedbackStudioConfig) -> Unit,
    onPreviewVoice: (VoiceFeedbackStudioConfig) -> Unit,
    onOpenSystemTtsSettings: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val pool = remember(snapshot.availableVoices, config.offlineOnly) {
        snapshot.availableVoices.filter { if (config.offlineOnly) it.isOffline else true }
    }
    val maleCount = pool.count { it.gender == VoiceGenderHint.MALE }
    val femaleCount = pool.count { it.gender == VoiceGenderHint.FEMALE }
    val filteredVoices = remember(pool, config.genderFilter) {
        when (config.genderFilter) {
            VoiceGenderFilter.AUTO -> pool
            VoiceGenderFilter.MALE -> pool.filter { it.gender == VoiceGenderHint.MALE }
            VoiceGenderFilter.FEMALE -> pool.filter { it.gender == VoiceGenderHint.FEMALE }
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.voice_studio_voices_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                VoiceGenderFilter.entries.forEach { filter ->
                    val count = when (filter) {
                        VoiceGenderFilter.AUTO -> pool.size
                        VoiceGenderFilter.MALE -> maleCount
                        VoiceGenderFilter.FEMALE -> femaleCount
                    }
                    val selected = config.genderFilter == filter
                    FilterChip(
                        selected = selected,
                        onClick = {
                            onConfigChange(
                                config.copy(
                                    genderFilter = filter,
                                    preferredVoiceName = null
                                )
                            )
                        },
                        label = { Text("${filter.label} ($count)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accentContainer,
                            selectedLabelColor = palette.textPrimary
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("voice_studio_gender_${filter.key}")
                    )
                }
            }

            // Auto-best option row
            VoiceOptionRow(
                title = stringResource(R.string.voice_studio_auto_voice_title),
                subtitle = stringResource(R.string.voice_studio_auto_voice_desc),
                badgeText = if (config.offlineOnly) "Offline Best" else "Auto Best",
                isOffline = config.offlineOnly,
                isSelected = config.preferredVoiceName == null,
                onSelect = { onConfigChange(config.copy(preferredVoiceName = null)) },
                onPreview = { onPreviewVoice(config.copy(preferredVoiceName = null)) },
                testTag = "voice_studio_option_auto"
            )

            if (filteredVoices.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.panelElevated.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("voice_studio_no_voices_notice")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = when (config.genderFilter) {
                                VoiceGenderFilter.MALE -> stringResource(R.string.voice_studio_no_male_voices)
                                VoiceGenderFilter.FEMALE -> stringResource(R.string.voice_studio_no_female_voices)
                                VoiceGenderFilter.AUTO -> stringResource(R.string.voice_studio_no_installed_voices)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                        OutlinedButton(
                            onClick = onOpenSystemTtsSettings,
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(stringResource(R.string.voice_studio_open_tts_settings))
                        }
                    }
                }
            } else {
                filteredVoices.take(12).forEach { voice ->
                    val isSelected = config.preferredVoiceName == voice.name ||
                        (config.preferredVoiceName == null && snapshot.activeVoiceName == voice.name)
                    VoiceOptionRow(
                        title = voice.displayName,
                        subtitle = "${voice.localeLabel} • ${voice.qualityLabel}",
                        badgeText = if (voice.isOffline) "Offline" else "Network",
                        isOffline = voice.isOffline,
                        isSelected = isSelected,
                        onSelect = { onConfigChange(config.copy(preferredVoiceName = voice.name)) },
                        onPreview = { onPreviewVoice(config.copy(preferredVoiceName = voice.name)) },
                        testTag = "voice_studio_voice_${voice.name}"
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceOptionRow(
    title: String,
    subtitle: String,
    badgeText: String,
    isOffline: Boolean,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onPreview: () -> Unit,
    testTag: String
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) palette.accentContainer.copy(alpha = 0.72f) else palette.panelElevated.copy(alpha = 0.45f),
        border = BorderStroke(
            width = 1.dp,
            color = if (isSelected) palette.accent else palette.borderSubtle
        ),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onSelect)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (isSelected) AutoDeckKiaNavGlyphs.checkCircle(filled = true) else AutoDeckKiaVehicleMediaGlyphs.mic(),
                contentDescription = null,
                tint = if (isSelected) palette.accent else palette.textSecondary,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (isOffline) palette.accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f)
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isOffline) palette.accent else MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
            IconButton(
                onClick = onPreview,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("${testTag}_preview")
            ) {
                Icon(
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.volume(muted = false),
                    contentDescription = stringResource(R.string.voice_studio_preview_cd, title),
                    tint = palette.accent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
