package com.example.ui.splitscreen

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.example.launcher.InstalledApp
import com.example.splitscreen.AppSplitFilter
import com.example.splitscreen.AppSplitSupportStatus
import com.example.splitscreen.InstalledAppSplitCapability
import com.example.splitscreen.SmartSplitScreenConfig
import com.example.splitscreen.SmartSplitScreenController
import com.example.splitscreen.SplitLaunchOutcome
import com.example.splitscreen.SplitPaneModule
import com.example.splitscreen.SplitRatioPreset
import com.example.splitscreen.SplitScreenMode
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.StyledAppIcon
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground

private enum class PaneSide { LEFT, RIGHT }

@Composable
fun SmartSplitScreen(
    config: SmartSplitScreenConfig,
    liveData: SplitPaneLiveData,
    actions: SplitPaneActions,
    isInMultiWindowMode: Boolean,
    onUpdateConfig: (SmartSplitScreenConfig) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    capabilitiesOverride: List<InstalledAppSplitCapability>? = null,
    onLaunchAdjacentOverride: ((InstalledAppSplitCapability) -> SplitLaunchOutcome)? = null
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val context = LocalContext.current
    val safeConfig = remember(config) { config.sanitized() }

    var activePickerSide by remember { mutableStateOf<PaneSide?>(null) }
    var appFilter by rememberSaveable { mutableStateOf(AppSplitFilter.ALL) }
    var launchDialogOutcome by remember { mutableStateOf<SplitLaunchOutcome?>(null) }
    var transientStatus by remember { mutableStateOf<String?>(null) }

    val capabilities = remember(liveData.installedApps, capabilitiesOverride) {
        capabilitiesOverride ?: liveData.installedApps.map { app ->
            SmartSplitScreenController.probeAppSplitCapability(context.packageManager, app)
        }
    }

    val filteredCapabilities = remember(capabilities, appFilter) {
        when (appFilter) {
            AppSplitFilter.ALL -> capabilities
            AppSplitFilter.READY -> capabilities.filter {
                it.supportStatus == AppSplitSupportStatus.RESIZEABLE ||
                    it.supportStatus == AppSplitSupportStatus.RESIZEABLE_VIA_SDK
            }
            AppSplitFilter.RESTRICTED -> capabilities.filter {
                it.supportStatus == AppSplitSupportStatus.UNRESIZEABLE ||
                    it.supportStatus == AppSplitSupportStatus.UNKNOWN
            }
        }
    }

    BackHandler(onBack = onBack)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .testTag("smart_split_screen")
    ) {
        ThemeDecorativeBackground(palette = palette, intensity = 0.7f)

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
                        .testTag("split_screen_back_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                        contentDescription = stringResource(R.string.cd_back),
                        tint = palette.iconPrimary
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.split_screen_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isInMultiWindowMode) {
                            stringResource(R.string.split_screen_status_active)
                        } else {
                            stringResource(R.string.split_screen_status_cockpit)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isInMultiWindowMode) palette.statusGreen else palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isInMultiWindowMode) palette.statusGreen.copy(alpha = 0.16f) else palette.accentContainer,
                    border = BorderStroke(
                        1.dp,
                        if (isInMultiWindowMode) palette.statusGreen.copy(alpha = 0.5f) else palette.accent.copy(alpha = 0.45f)
                    )
                ) {
                    Text(
                        text = if (isInMultiWindowMode) "OS Split Active" else "Offline Ready",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isInMultiWindowMode) palette.statusGreen else palette.accent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // Mode Toggle Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = safeConfig.preferredMode == SplitScreenMode.DUAL_PANE_COCKPIT,
                    onClick = {
                        playUiClick()
                        onUpdateConfig(safeConfig.copy(preferredMode = SplitScreenMode.DUAL_PANE_COCKPIT))
                    },
                    label = { Text(stringResource(R.string.split_screen_mode_cockpit), maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.accentContainer,
                        selectedLabelColor = palette.accent
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("split_mode_cockpit")
                )
                FilterChip(
                    selected = safeConfig.preferredMode == SplitScreenMode.ANDROID_OS_SPLIT,
                    onClick = {
                        playUiClick()
                        onUpdateConfig(safeConfig.copy(preferredMode = SplitScreenMode.ANDROID_OS_SPLIT))
                    },
                    label = { Text(stringResource(R.string.split_screen_mode_android), maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.accentContainer,
                        selectedLabelColor = palette.accent
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("split_mode_android")
                )

                if (safeConfig.preferredMode == SplitScreenMode.DUAL_PANE_COCKPIT) {
                    Spacer(modifier = Modifier.width(6.dp))
                    SplitRatioPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = safeConfig.ratioPreset == preset,
                            onClick = {
                                playUiClick()
                                onUpdateConfig(safeConfig.copy(ratioPreset = preset))
                            },
                            label = { Text(preset.label, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.panelElevated,
                                selectedLabelColor = palette.textPrimary
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("split_ratio_${preset.key}")
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            playUiClick()
                            onUpdateConfig(safeConfig.swapped())
                        },
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("split_screen_swap_button")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.arrowUpDown(),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.split_screen_swap_panes), maxLines = 1)
                    }
                }
            }

            if (safeConfig.preferredMode == SplitScreenMode.DUAL_PANE_COCKPIT) {
                DualPaneCockpitLayout(
                    config = safeConfig,
                    liveData = liveData,
                    actions = actions,
                    onChangeLeft = { activePickerSide = PaneSide.LEFT },
                    onChangeRight = { activePickerSide = PaneSide.RIGHT },
                    modifier = Modifier.weight(1f)
                )
            } else {
                AndroidOsSplitPanel(
                    isInMultiWindowMode = isInMultiWindowMode,
                    filter = appFilter,
                    capabilities = filteredCapabilities,
                    transientStatus = transientStatus,
                    onFilterChange = { appFilter = it },
                    onOpenAccessibility = {
                        val opened = SmartSplitScreenController.openAccessibilitySettings(context)
                        if (!opened) transientStatus = "Accessibility Settings unavailable on this unit."
                    },
                    onLaunchAdjacent = { cap ->
                        val outcome = onLaunchAdjacentOverride?.invoke(cap)
                            ?: SmartSplitScreenController.launchAppAdjacent(
                                context = context,
                                capability = cap,
                                isCurrentlyInMultiWindow = isInMultiWindowMode
                            )
                        when (outcome) {
                            is SplitLaunchOutcome.LaunchedAdjacent -> {
                                transientStatus = "Launched ${outcome.appLabel} adjacent."
                            }
                            is SplitLaunchOutcome.LaunchedNormally -> {
                                transientStatus = "Opened ${outcome.appLabel}."
                            }
                            else -> launchDialogOutcome = outcome
                        }
                    },
                    onOpenAppInfo = { pkg ->
                        val opened = SmartSplitScreenController.openAppDetailsSettings(context, pkg)
                        if (!opened) transientStatus = "App Info settings unavailable."
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    activePickerSide?.let { side ->
        val currentModule = if (side == PaneSide.LEFT) safeConfig.leftPane else safeConfig.rightPane
        PaneModulePickerDialog(
            title = if (side == PaneSide.LEFT) {
                stringResource(R.string.split_screen_picker_left_title)
            } else {
                stringResource(R.string.split_screen_picker_right_title)
            },
            selectedModule = currentModule,
            onSelect = { chosen ->
                val updated = if (side == PaneSide.LEFT) {
                    if (chosen == safeConfig.rightPane) {
                        safeConfig.swapped()
                    } else {
                        safeConfig.copy(leftPane = chosen)
                    }
                } else {
                    if (chosen == safeConfig.leftPane) {
                        safeConfig.swapped()
                    } else {
                        safeConfig.copy(rightPane = chosen)
                    }
                }
                onUpdateConfig(updated.sanitized())
                activePickerSide = null
            },
            onDismiss = { activePickerSide = null }
        )
    }

    launchDialogOutcome?.let { outcome ->
        SplitLaunchFeedbackDialog(
            outcome = outcome,
            onOpenNormally = { app ->
                val normalOutcome = SmartSplitScreenController.launchAppNormally(context, app)
                transientStatus = when (normalOutcome) {
                    is SplitLaunchOutcome.LaunchedNormally -> "Opened ${normalOutcome.appLabel} normally."
                    is SplitLaunchOutcome.Failed -> normalOutcome.reason
                    else -> null
                }
                launchDialogOutcome = null
            },
            onOpenAccessibility = {
                SmartSplitScreenController.openAccessibilitySettings(context)
                launchDialogOutcome = null
            },
            onDismiss = { launchDialogOutcome = null }
        )
    }
}

@Composable
private fun DualPaneCockpitLayout(
    config: SmartSplitScreenConfig,
    liveData: SplitPaneLiveData,
    actions: SplitPaneActions,
    onChangeLeft: () -> Unit,
    onChangeRight: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val useSideBySide = maxWidth >= 560.dp
        if (useSideBySide) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SplitPaneCard(
                    module = config.leftPane,
                    liveData = liveData,
                    actions = actions,
                    changeButtonTag = "split_screen_change_left",
                    cardTag = "split_left_pane",
                    onChangeClick = onChangeLeft,
                    modifier = Modifier
                        .weight(config.ratioPreset.leftWeight)
                        .fillMaxHeight()
                )
                SplitPaneCard(
                    module = config.rightPane,
                    liveData = liveData,
                    actions = actions,
                    changeButtonTag = "split_screen_change_right",
                    cardTag = "split_right_pane",
                    onChangeClick = onChangeRight,
                    modifier = Modifier
                        .weight(config.ratioPreset.rightWeight)
                        .fillMaxHeight()
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SplitPaneCard(
                    module = config.leftPane,
                    liveData = liveData,
                    actions = actions,
                    changeButtonTag = "split_screen_change_left",
                    cardTag = "split_left_pane",
                    onChangeClick = onChangeLeft,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
                SplitPaneCard(
                    module = config.rightPane,
                    liveData = liveData,
                    actions = actions,
                    changeButtonTag = "split_screen_change_right",
                    cardTag = "split_right_pane",
                    onChangeClick = onChangeRight,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun SplitPaneCard(
    module: SplitPaneModule,
    liveData: SplitPaneLiveData,
    actions: SplitPaneActions,
    changeButtonTag: String,
    cardTag: String,
    onChangeClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier.testTag(cardTag)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.panelTop.copy(alpha = 0.55f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = splitPaneModuleIcon(module),
                    contentDescription = module.title,
                    tint = palette.accent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = module.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = { playUiClick(); onChangeClick() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag(changeButtonTag)
                ) {
                    Text(stringResource(R.string.split_screen_change_pane), maxLines = 1)
                }
                IconButton(
                    onClick = { playUiClick(); actions.onOpenFullModule(module) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("${cardTag}_open_full")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.expand(),
                        contentDescription = stringResource(R.string.split_screen_full_screen),
                        tint = palette.iconPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                SplitPaneBodyContent(
                    module = module,
                    data = liveData,
                    actions = actions
                )
            }
        }
    }
}

@Composable
private fun AndroidOsSplitPanel(
    isInMultiWindowMode: Boolean,
    filter: AppSplitFilter,
    capabilities: List<InstalledAppSplitCapability>,
    transientStatus: String?,
    onFilterChange: (AppSplitFilter) -> Unit,
    onOpenAccessibility: () -> Unit,
    onLaunchAdjacent: (InstalledAppSplitCapability) -> Unit,
    onOpenAppInfo: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = palette.panelMid,
            border = BorderStroke(
                1.dp,
                if (isInMultiWindowMode) palette.statusGreen.copy(alpha = 0.45f) else palette.warningAmber.copy(alpha = 0.5f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("split_os_limitation_card")
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = if (isInMultiWindowMode) {
                        AutoDeckKiaNavGlyphs.checkCircle(filled = true)
                    } else {
                        AutoDeckKiaNavGlyphs.info()
                    },
                    contentDescription = null,
                    tint = if (isInMultiWindowMode) palette.statusGreen else palette.warningAmber,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (isInMultiWindowMode) {
                            stringResource(R.string.split_screen_status_active)
                        } else {
                            stringResource(R.string.split_screen_os_limitation_note)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textPrimary
                    )
                    if (!transientStatus.isNullOrBlank()) {
                        Text(
                            text = transientStatus,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accent
                        )
                    }
                }
                OutlinedButton(
                    onClick = { playUiClick(); onOpenAccessibility() },
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("split_open_accessibility_button")
                ) {
                    Text(stringResource(R.string.split_screen_open_accessibility), maxLines = 1)
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AppSplitFilter.entries.forEach { entry ->
                val tag = when (entry) {
                    AppSplitFilter.ALL -> "split_filter_all"
                    AppSplitFilter.READY -> "split_filter_ready"
                    AppSplitFilter.RESTRICTED -> "split_filter_restricted"
                }
                FilterChip(
                    selected = filter == entry,
                    onClick = { playUiClick(); onFilterChange(entry) },
                    label = { Text(entry.label, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.accentContainer,
                        selectedLabelColor = palette.accent
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag(tag)
                )
            }
        }

        if (capabilities.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.split_screen_no_apps),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                items(
                    items = capabilities,
                    key = { "${it.app.packageName}/${it.app.activityName}" }
                ) { cap ->
                    val badgeColor = when (cap.supportStatus) {
                        AppSplitSupportStatus.RESIZEABLE -> palette.statusGreen
                        AppSplitSupportStatus.RESIZEABLE_VIA_SDK -> palette.accent
                        AppSplitSupportStatus.UNRESIZEABLE -> palette.errorCoral
                        AppSplitSupportStatus.UNKNOWN -> palette.warningAmber
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = palette.panelMid,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("split_app_row_${cap.app.packageName}")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            StyledAppIcon(
                                drawable = cap.app.icon,
                                contentDescription = cap.app.label,
                                cacheKey = cap.app.packageName,
                                modifier = Modifier.size(42.dp)
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = cap.app.label,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = badgeColor.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = cap.supportStatus.label,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = badgeColor,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = cap.reason,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(
                                onClick = { playUiClick(); onOpenAppInfo(cap.app.packageName) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("split_app_info_${cap.app.packageName}")
                            ) {
                                Text(stringResource(R.string.split_screen_app_info), maxLines = 1)
                            }
                            Button(
                                onClick = { playUiClick(); onLaunchAdjacent(cap) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (cap.isExplicitlyRestricted) palette.panelElevated else palette.accent,
                                    contentColor = if (cap.isExplicitlyRestricted) palette.textPrimary else palette.onAccent
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("split_launch_btn_${cap.app.packageName}")
                            ) {
                                Text(stringResource(R.string.split_screen_launch_adjacent), maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PaneModulePickerDialog(
    title: String,
    selectedModule: SplitPaneModule,
    onSelect: (SplitPaneModule) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        modifier = Modifier.testTag("split_picker_dialog"),
        title = { Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SplitPaneModule.entries.forEach { module ->
                    val isSelected = module == selectedModule
                    Surface(
                        onClick = { playUiClick(); onSelect(module) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) palette.accentContainer else palette.panelElevated,
                        border = BorderStroke(1.dp, if (isSelected) palette.accent else palette.borderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("split_picker_item_${module.key}")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = splitPaneModuleIcon(module),
                                contentDescription = null,
                                tint = if (isSelected) palette.accent else palette.textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = module.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = module.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = AutoDeckKiaNavGlyphs.check(),
                                    contentDescription = "Selected",
                                    tint = palette.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
private fun SplitLaunchFeedbackDialog(
    outcome: SplitLaunchOutcome,
    onOpenNormally: (InstalledApp) -> Unit,
    onOpenAccessibility: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val (title, body, targetApp) = when (outcome) {
        is SplitLaunchOutcome.RequiresSystemSplitMode -> Triple(
            "Enter System Split-Screen First",
            outcome.reason,
            outcome.app
        )
        is SplitLaunchOutcome.UnsupportedApp -> Triple(
            stringResource(R.string.split_screen_unsupported_title),
            "${outcome.app.label}: ${outcome.reason}",
            outcome.app
        )
        is SplitLaunchOutcome.Failed -> Triple(
            "Could Not Launch Adjacent",
            "${outcome.appLabel}: ${outcome.reason}",
            null
        )
        else -> return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelMid,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textSecondary,
        modifier = Modifier.testTag("split_launch_dialog"),
        title = { Text(title) },
        text = { Text(body, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            if (targetApp != null) {
                Button(
                    onClick = { onOpenNormally(targetApp) },
                    modifier = Modifier.testTag("split_dialog_open_normal")
                ) {
                    Text(stringResource(R.string.split_screen_open_normal))
                }
            } else {
                TextButton(onClick = onDismiss) { Text("OK") }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (outcome is SplitLaunchOutcome.RequiresSystemSplitMode) {
                    TextButton(onClick = onOpenAccessibility) {
                        Text(stringResource(R.string.split_screen_open_accessibility))
                    }
                }
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    )
}
