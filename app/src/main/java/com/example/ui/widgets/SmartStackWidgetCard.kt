package com.example.ui.widgets

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.widgets.AutoDeckWidgetType
import com.example.widgets.SmartStackConfig
import com.example.widgets.SmartStackResolver
import com.example.widgets.WidgetSpanSize
import kotlinx.coroutines.delay

/**
 * Interactive Smart Stack card displaying one live member widget at a time with:
 * - Real context-aware priority via [SmartStackResolver]
 * - Manual prev/next controls & dot indicators
 * - Configurable & disableable auto-rotation timer
 */
@Composable
fun SmartStackWidgetBody(
    config: SmartStackConfig,
    spanSize: WidgetSpanSize,
    data: WidgetDashboardDataSnapshot,
    actions: WidgetDashboardActions,
    analogClockStyleConfig: AnalogClockStyleConfig,
    isEditMode: Boolean,
    onOpenConfigure: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val cleanConfig = remember(config) { config.sanitized() }
    val members = cleanConfig.memberTypes

    var autoIndex by remember { mutableIntStateOf(0) }
    var manualIndex by remember { mutableIntStateOf(-1) }
    var lastConnectivitySignature by remember {
        mutableStateOf("${data.systemStatus.isBluetoothConnected}_${data.systemStatus.isWifiConnected}_${data.usbStorageCount}")
    }
    var recentConnectivityChanged by remember { mutableStateOf(false) }

    val currentConnSignature =
        "${data.systemStatus.isBluetoothConnected}_${data.systemStatus.isWifiConnected}_${data.usbStorageCount}"

    LaunchedEffect(currentConnSignature) {
        if (currentConnSignature != lastConnectivitySignature) {
            lastConnectivitySignature = currentConnSignature
            recentConnectivityChanged = true
            delay(20_000L)
            recentConnectivityChanged = false
        }
    }

    LaunchedEffect(cleanConfig.autoRotateEnabled, cleanConfig.rotationIntervalSeconds, isEditMode, manualIndex, members.size) {
        if (!cleanConfig.autoRotateEnabled || isEditMode || members.size <= 1) return@LaunchedEffect
        while (true) {
            delay(cleanConfig.rotationIntervalSeconds * 1000L)
            // After a manual peek interval, return control to context/auto rotation
            manualIndex = -1
            autoIndex = (autoIndex + 1) % members.size
        }
    }

    val resolution = remember(
        cleanConfig,
        manualIndex,
        autoIndex,
        data.mediaState.isPlaying,
        data.systemStatus.isBluetoothConnected,
        data.systemStatus.isWifiConnected,
        data.vehicleProfile,
        data.calendar,
        recentConnectivityChanged
    ) {
        SmartStackResolver.resolve(
            config = cleanConfig,
            manualIndex = manualIndex,
            autoIndex = autoIndex,
            mediaState = data.mediaState,
            systemStatus = data.systemStatus,
            vehicleProfile = data.vehicleProfile,
            calendar = data.calendar,
            recentConnectivityChanged = recentConnectivityChanged
        )
    }

    val isCompact = spanSize == WidgetSpanSize.COMPACT_1X1

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("smart_stack_widget_body"),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Context badge + active widget subtitle
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = widgetTypeIcon(resolution.activeType),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = resolution.activeType.title,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = if (resolution.isContextOverride) palette.accentContainer else palette.panelElevated,
                border = BorderStroke(
                    1.dp,
                    if (resolution.isContextOverride) palette.accent.copy(alpha = 0.7f) else palette.borderSubtle
                ),
                modifier = Modifier.testTag("smart_stack_reason_badge")
            ) {
                Text(
                    text = resolution.reasonLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                    color = if (resolution.isContextOverride) palette.accent else palette.textSecondary,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    maxLines = 1
                )
            }
        }

        // Animated active widget body
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            AnimatedContent(
                targetState = resolution.activeType,
                transitionSpec = {
                    (fadeIn() + slideInVertically { it / 5 }) togetherWith
                        (fadeOut() + slideOutVertically { -it / 5 })
                },
                label = "smart_stack_transition"
            ) { activeType ->
                WidgetTileBodyContent(
                    type = activeType,
                    spanSize = spanSize,
                    data = data,
                    actions = actions,
                    analogClockStyleConfig = analogClockStyleConfig,
                    isPreviewOnly = false
                )
            }
        }

        // Bottom controls: Prev | Dots | Next (+ Configure when medium/large)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = {
                        playUiClick()
                        val prev = (resolution.activeIndex - 1 + members.size) % members.size
                        manualIndex = prev
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("smart_stack_prev_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.chevronLeft(),
                        contentDescription = stringResource(R.string.cd_smart_stack_prev),
                        tint = palette.textPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }

                if (!isCompact) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    ) {
                        members.forEachIndexed { idx, _ ->
                            val selected = idx == resolution.activeIndex
                            Box(
                                modifier = Modifier
                                    .size(if (selected) 7.dp else 5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) palette.accent else palette.textSecondary.copy(alpha = 0.4f)
                                    )
                                    .clickable {
                                        playUiClick()
                                        manualIndex = idx
                                    }
                                    .testTag("smart_stack_dot_$idx")
                            )
                        }
                    }
                } else {
                    Text(
                        text = "${resolution.activeIndex + 1}/${members.size}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.textSecondary
                    )
                }

                IconButton(
                    onClick = {
                        playUiClick()
                        val next = (resolution.activeIndex + 1) % members.size
                        manualIndex = next
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("smart_stack_next_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.chevronRight(),
                        contentDescription = stringResource(R.string.cd_smart_stack_next),
                        tint = palette.textPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (!isCompact) {
                TextButton(
                    onClick = { playUiClick(); onOpenConfigure() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("smart_stack_configure_button")
                ) {
                    Text(
                        text = "Stack",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.accent
                    )
                }
            }
        }
    }
}

@Composable
fun SmartStackEditorDialog(
    initialConfig: SmartStackConfig,
    onSave: (SmartStackConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    var draft by remember(initialConfig) { mutableStateOf(initialConfig.sanitized()) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = palette.panelMid,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, palette.borderSubtle),
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .widthIn(max = 680.dp)
                .fillMaxHeight(0.86f)
                .testTag("smart_stack_editor_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.widgets_smart_stack_configure),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    IconButton(
                        onClick = { playUiClick(); onDismiss() },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(AutoDeckKiaNavGlyphs.close(), contentDescription = stringResource(R.string.cd_close), tint = palette.textSecondary)
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Surface(
                            color = palette.panelElevated,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = stringResource(R.string.widgets_smart_stack_auto_rotate),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.textPrimary
                                    )
                                    Switch(
                                        checked = draft.autoRotateEnabled,
                                        onCheckedChange = { draft = draft.copy(autoRotateEnabled = it) },
                                        modifier = Modifier.testTag("smart_stack_auto_rotate_switch")
                                    )
                                }

                                Text(
                                    text = stringResource(R.string.widgets_smart_stack_interval),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textSecondary
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SmartStackConfig.ROTATION_OPTIONS_SECONDS.forEach { sec ->
                                        val selected = draft.rotationIntervalSeconds == sec
                                        Surface(
                                            onClick = {
                                                playUiClick()
                                                draft = draft.copy(rotationIntervalSeconds = sec)
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (selected) palette.accentContainer else palette.panelMid,
                                            border = BorderStroke(1.dp, if (selected) palette.accent else palette.borderSubtle),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("smart_stack_interval_${sec}s")
                                        ) {
                                            Text(
                                                text = "${sec}s",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (selected) palette.accent else palette.textPrimary,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Surface(
                            color = palette.panelElevated,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, palette.borderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.widgets_smart_stack_priority),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.textPrimary
                                )
                                StackToggleRow("Music Playing", draft.prioritizeMusicPlayback, "smart_stack_prio_music") {
                                    draft = draft.copy(prioritizeMusicPlayback = it)
                                }
                                StackToggleRow("Vehicle Care & Expiry Alerts", draft.prioritizeVehicleCare, "smart_stack_prio_care") {
                                    draft = draft.copy(prioritizeVehicleCare = it)
                                }
                                StackToggleRow("Upcoming Calendar Events", draft.prioritizeCalendar, "smart_stack_prio_calendar") {
                                    draft = draft.copy(prioritizeCalendar = it)
                                }
                                StackToggleRow("Connectivity Changes", draft.prioritizeConnectivity, "smart_stack_prio_conn") {
                                    draft = draft.copy(prioritizeConnectivity = it)
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = "Included Widgets (${draft.memberTypes.size}/${SmartStackConfig.MAX_STACK_ITEMS})",
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textSecondary,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    items(AutoDeckWidgetType.stackEligibleTypes, key = { it.key }) { type ->
                        val checked = draft.memberTypes.contains(type)
                        val canToggleOn = draft.memberTypes.size < SmartStackConfig.MAX_STACK_ITEMS
                        val canToggleOff = draft.memberTypes.size > 1
                        Surface(
                            color = palette.panelElevated,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (checked) palette.accent.copy(alpha = 0.6f) else palette.borderSubtle
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    playUiClick()
                                    if (checked && canToggleOff) {
                                        draft = draft.copy(memberTypes = draft.memberTypes - type)
                                    } else if (!checked && canToggleOn) {
                                        draft = draft.copy(memberTypes = draft.memberTypes + type)
                                    }
                                }
                                .testTag("smart_stack_member_${type.key}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { wantChecked ->
                                        if (!wantChecked && canToggleOff) {
                                            draft = draft.copy(memberTypes = draft.memberTypes - type)
                                        } else if (wantChecked && canToggleOn) {
                                            draft = draft.copy(memberTypes = draft.memberTypes + type)
                                        }
                                    }
                                )
                                Icon(
                                    imageVector = widgetTypeIcon(type),
                                    contentDescription = null,
                                    tint = if (checked) palette.accent else palette.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = type.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.textPrimary,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = type.category.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { playUiClick(); draft = SmartStackConfig() },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("smart_stack_reset_button")
                    ) {
                        Text(stringResource(R.string.widgets_gallery_restore_default), color = palette.textSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { playUiClick(); onSave(draft.sanitized()) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("smart_stack_save_button")
                    ) {
                        Text(stringResource(R.string.widgets_done_editing))
                    }
                }
            }
        }
    }
}

@Composable
private fun StackToggleRow(
    label: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = palette.textPrimary, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange, modifier = Modifier.testTag(testTag))
    }
}
