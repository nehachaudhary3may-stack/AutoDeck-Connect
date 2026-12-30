package com.example.ui.voice

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.voice.OfflineVoiceAvailability
import com.example.voice.PhraseValidationResult
import com.example.voice.VoiceCommandCatalog
import com.example.voice.VoiceCommandCategory
import com.example.voice.VoiceCommandCustomizerConfig
import com.example.voice.VoiceCommandDefinition
import com.example.voice.VoiceCommandTestEvaluator
import com.example.voice.VoiceCommandTestResult
import com.example.voice.WakeWordUiState

@Composable
fun VoiceCommandCustomizerScreen(
    config: VoiceCommandCustomizerConfig,
    wakeWordEnabled: Boolean,
    voiceLanguageTag: String,
    wakeWordState: WakeWordUiState,
    voiceAvailability: OfflineVoiceAvailability,
    onBack: () -> Unit,
    onToggleCommandEnabled: (commandId: String, enabled: Boolean) -> Unit,
    onAddCustomPhrase: (commandId: String, rawPhrase: String) -> PhraseValidationResult,
    onRemoveCustomPhrase: (commandId: String, phrase: String) -> Unit,
    onResetCommand: (commandId: String) -> Unit,
    onResetAllCommands: () -> Unit,
    onStartLiveMicTest: () -> Unit,
    onOpenVoiceFeedbackStudio: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    BackHandler(onBack = onBack)

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<VoiceCommandCategory?>(null) }
    var editingCommand by remember { mutableStateOf<VoiceCommandDefinition?>(null) }
    var showResetAllConfirm by remember { mutableStateOf(false) }
    var compactTabIndex by remember { mutableIntStateOf(0) } // 0 = Commands, 1 = Test & Examples

    var testInput by remember { mutableStateOf("") }
    var testResult by remember { mutableStateOf<VoiceCommandTestResult>(VoiceCommandTestResult.Empty) }

    val filteredDefinitions = remember(searchQuery, selectedCategory, config) {
        val q = searchQuery.trim().lowercase()
        VoiceCommandCatalog.allDefinitions.filter { def ->
            val categoryOk = selectedCategory == null || def.category == selectedCategory
            if (!categoryOk) return@filter false
            if (q.isEmpty()) return@filter true
            def.title.lowercase().contains(q) ||
                def.description.lowercase().contains(q) ||
                def.defaultPhrases.any { it.lowercase().contains(q) } ||
                config.customPhrasesFor(def.id).any { it.lowercase().contains(q) }
        }
    }

    val exampleChips = remember(config) {
        buildList {
            VoiceCommandCatalog.allDefinitions.forEach { def ->
                config.customPhrasesFor(def.id).firstOrNull()?.let { add(it) }
            }
            addAll(
                listOf(
                    "open maps",
                    "play music",
                    "volume up",
                    "check insurance",
                    "read reminders",
                    "open youtube",
                    "turn on ac"
                )
            )
        }.distinct().take(10)
    }

    val runDryRun: (String) -> Unit = { phrase ->
        testResult = VoiceCommandTestEvaluator.evaluateDryRun(
            rawPhrase = phrase,
            config = config,
            languageTag = voiceLanguageTag
        )
    }

    val topInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout)
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .windowInsetsPadding(topInsets)
            .navigationBarsPadding()
            .testTag("voice_customizer_screen")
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
                modifier = Modifier.testTag("voice_customizer_back_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                    contentDescription = stringResource(R.string.cd_back),
                    tint = palette.textPrimary
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.voice_customizer_title),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(
                        R.string.voice_customizer_summary,
                        config.enabledCount(),
                        VoiceCommandCatalog.allDefinitions.size,
                        config.totalCustomPhraseCount()
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("voice_customizer_summary_text")
                )
            }

            if (onOpenVoiceFeedbackStudio != null) {
                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onOpenVoiceFeedbackStudio()
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("voice_customizer_open_studio_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.tune(),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.voice_studio_open_cta), maxLines = 1)
                }
            }

            OutlinedButton(
                onClick = {
                    playUiClick()
                    showResetAllConfirm = true
                },
                enabled = config.entries.isNotEmpty(),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("voice_customizer_reset_all_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.refresh(),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.voice_customizer_reset_all), maxLines = 1)
            }
        }

        HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.65f))

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val isWide = maxWidth >= 780.dp

            val commandsPane: @Composable (Modifier) -> Unit = { paneMod ->
                Column(
                    modifier = paneMod,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VoiceEngineStatusBanner(
                        wakeWordEnabled = wakeWordEnabled,
                        wakeWordState = wakeWordState,
                        availability = voiceAvailability
                    )

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        leadingIcon = {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.search(),
                                contentDescription = null,
                                tint = palette.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = if (searchQuery.isNotEmpty()) {
                            {
                                IconButton(
                                    onClick = {
                                        playUiClick()
                                        searchQuery = ""
                                    }
                                ) {
                                    Icon(
                                        imageVector = AutoDeckKiaNavGlyphs.close(),
                                        contentDescription = "Clear search",
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        } else null,
                        placeholder = { Text(stringResource(R.string.voice_customizer_search_hint)) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.accent,
                            unfocusedBorderColor = palette.borderSubtle,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary,
                            cursorColor = palette.accent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("voice_customizer_search_input")
                    )

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        item {
                            FilterChip(
                                selected = selectedCategory == null,
                                onClick = {
                                    playUiClick()
                                    selectedCategory = null
                                },
                                label = { Text(stringResource(R.string.voice_customizer_filter_all)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.accentContainer,
                                    selectedLabelColor = palette.textPrimary
                                ),
                                modifier = Modifier.testTag("voice_filter_all")
                            )
                        }
                        items(VoiceCommandCategory.entries) { category ->
                            FilterChip(
                                selected = selectedCategory == category,
                                onClick = {
                                    playUiClick()
                                    selectedCategory = if (selectedCategory == category) null else category
                                },
                                label = { Text(category.displayName) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.accentContainer,
                                    selectedLabelColor = palette.textPrimary
                                ),
                                modifier = Modifier.testTag("voice_filter_${category.key}")
                            )
                        }
                    }

                    if (filteredDefinitions.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.voice_customizer_no_results),
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .testTag("voice_customizer_command_list"),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 16.dp)
                        ) {
                            items(filteredDefinitions, key = { it.id }) { def ->
                                VoiceCommandCard(
                                    definition = def,
                                    enabled = config.isEnabled(def.id),
                                    customPhrases = config.customPhrasesFor(def.id),
                                    onToggleEnabled = { onToggleCommandEnabled(def.id, it) },
                                    onAddPhraseClick = { editingCommand = def },
                                    onRemoveCustomPhrase = { onRemoveCustomPhrase(def.id, it) },
                                    onResetCommand = { onResetCommand(def.id) },
                                    onTryPhrase = { phrase ->
                                        testInput = phrase
                                        runDryRun(phrase)
                                        if (!isWide) compactTabIndex = 1
                                    }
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
                    commandsPane(
                        Modifier
                            .weight(0.58f)
                            .fillMaxHeight()
                    )
                    Box(
                        modifier = Modifier
                            .weight(0.42f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                    ) {
                        VoiceCommandTestPanel(
                            testInput = testInput,
                            testResult = testResult,
                            exampleChips = exampleChips,
                            wakeWordState = wakeWordState,
                            availability = voiceAvailability,
                            onTestInputChange = { testInput = it },
                            onRunDryRunTest = runDryRun,
                            onStartLiveMicTest = onStartLiveMicTest
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = compactTabIndex == 0,
                            onClick = {
                                playUiClick()
                                compactTabIndex = 0
                            },
                            label = { Text(stringResource(R.string.voice_customizer_tab_commands)) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("voice_customizer_tab_commands")
                        )
                        FilterChip(
                            selected = compactTabIndex == 1,
                            onClick = {
                                playUiClick()
                                compactTabIndex = 1
                            },
                            label = { Text(stringResource(R.string.voice_customizer_tab_test)) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("voice_customizer_tab_test")
                        )
                    }
                    if (compactTabIndex == 0) {
                        commandsPane(
                            Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                        ) {
                            VoiceCommandTestPanel(
                                testInput = testInput,
                                testResult = testResult,
                                exampleChips = exampleChips,
                                wakeWordState = wakeWordState,
                                availability = voiceAvailability,
                                onTestInputChange = { testInput = it },
                                onRunDryRunTest = runDryRun,
                                onStartLiveMicTest = onStartLiveMicTest
                            )
                        }
                    }
                }
            }
        }
    }

    editingCommand?.let { target ->
        VoiceAddPhraseDialog(
            definition = target,
            config = config,
            onDismiss = { editingCommand = null },
            onSavePhrase = { raw -> onAddCustomPhrase(target.id, raw) }
        )
    }

    if (showResetAllConfirm) {
        AlertDialog(
            onDismissRequest = { showResetAllConfirm = false },
            containerColor = palette.panelTop,
            title = {
                Text(
                    text = stringResource(R.string.voice_customizer_reset_all_title),
                    color = palette.textPrimary
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.voice_customizer_reset_all_body),
                    color = palette.textSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        playUiClick()
                        onResetAllCommands()
                        showResetAllConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.errorCoral,
                        contentColor = palette.textPrimary
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("voice_customizer_reset_all_confirm")
                ) {
                    Text(stringResource(R.string.voice_customizer_reset_all))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showResetAllConfirm = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = palette.textSecondary),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(stringResource(R.string.theme_action_cancel))
                }
            }
        )
    }
}
