package com.example.ui.notifications

import android.graphics.drawable.Drawable
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.launcher.InstalledApp
import com.example.media.MediaUiState
import com.example.notifications.NotificationPriority
import com.example.notifications.NotificationSourceCategory
import com.example.notifications.SmartNotificationEngine
import com.example.notifications.SmartNotificationItem
import com.example.notifications.SmartNotificationUiState
import com.example.system.BrightnessUiState
import com.example.system.LocalUiSoundFeedback
import com.example.system.SystemStatusState
import com.example.system.VolumeUiState
import com.example.ui.icons.StyledAppIcon
import com.example.ui.theme.LocalAutoDeckTheme
import kotlin.math.roundToInt

/**
 * Clean, compact automotive Smart Notification Panel anchored to the right edge so it never
 * turns into a distracting full-screen popup while driving.
 */
@Composable
fun SmartNotificationPanelOverlay(
    visible: Boolean,
    state: SmartNotificationUiState,
    installedApps: List<InstalledApp>,
    onDismiss: () -> Unit,
    onClearOne: (String) -> Unit,
    onClearAll: () -> Unit,
    onToggleHideSensitive: (Boolean) -> Unit,
    onUpdateAppFilter: (allowAll: Boolean, allowedPackages: Set<String>) -> Unit,
    onOpenNotificationAccessSettings: () -> Unit,
    systemStatus: SystemStatusState = SystemStatusState(),
    brightnessState: BrightnessUiState = BrightnessUiState(),
    volumeState: VolumeUiState = VolumeUiState(),
    usbStorageCount: Int = 0,
    mediaState: MediaUiState = MediaUiState(),
    onBrightnessPercentChange: (Int) -> Unit = {},
    onRequestWriteSettings: () -> Unit = {},
    onToggleWifiClick: () -> Unit = {},
    onOpenHotspotSettingsClick: () -> Unit = {},
    onOpenBluetoothSettingsClick: () -> Unit = {},
    onVolumePercentChange: (Int) -> Unit = {},
    onToggleVolumeMute: () -> Unit = {},
    onMediaPlayPause: () -> Unit = {},
    onMediaNext: () -> Unit = {},
    onOpenMusicSources: () -> Unit = {},
    onToggleCategoryEnabled: (NotificationSourceCategory, Boolean) -> Unit = { _, _ -> },
    onClearHistory: () -> Unit = {},
    onRequestPostNotificationsPermission: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    var showAppFilterDialog by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableStateOf(NotificationPanelTab.ACTIVE) }

    if (visible) {
        BackHandler(onBack = onDismiss)
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(170)),
        exit = fadeOut(tween(150)),
        modifier = modifier.fillMaxSize()
    ) {
        val scrimInteraction = remember { MutableInteractionSource() }
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(
                        interactionSource = scrimInteraction,
                        indication = null,
                        onClick = onDismiss
                    )
                    .testTag("smart_notification_panel_scrim")
            )
            AnimatedVisibility(
                visible = visible,
                enter = slideInHorizontally(tween(220)) { it / 2 },
                exit = slideOutHorizontally(tween(180)) { it / 2 },
                modifier = Modifier.align(Alignment.CenterEnd)
            ) {
                Surface(
                    color = palette.notificationPanelBg,
                    shape = RoundedCornerShape(topStart = 22.dp, bottomStart = 22.dp),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    shadowElevation = 18.dp,
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(0.46f)
                        .widthIn(min = 320.dp, max = 440.dp)
                        .pointerInput(Unit) {
                            detectTapGestures { }
                        }
                        .testTag("smart_notification_panel")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Compact Header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaVehicleMediaGlyphs.bell(muted = false),
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = stringResource(R.string.notifications_panel_title),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.notificationTextPrimary
                                )
                                if (state.count > 0) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(palette.accent)
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                            .testTag("notification_panel_count_badge")
                                    ) {
                                        Text(
                                            text = state.count.toString(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = palette.onAccent
                                        )
                                    }
                                }
                            }

                            IconButton(
                                onClick = {
                                    playUiClick()
                                    onDismiss()
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("notification_panel_close_button")
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaNavGlyphs.close(),
                                    contentDescription = stringResource(R.string.notifications_close),
                                    tint = palette.notificationTextSecondary
                                )
                            }
                        }

                        // Quick Control Center (Date/Time, Power/Battery, USB, Wi-Fi/BT/Hotspot, Brightness, Volume, Music)
                        SmartQuickControlsSection(
                            systemStatus = systemStatus,
                            brightnessState = brightnessState,
                            volumeState = volumeState,
                            usbStorageCount = usbStorageCount,
                            mediaState = mediaState,
                            onBrightnessPercentChange = onBrightnessPercentChange,
                            onRequestWriteSettings = onRequestWriteSettings,
                            onToggleWifiClick = onToggleWifiClick,
                            onOpenHotspotSettingsClick = onOpenHotspotSettingsClick,
                            onOpenBluetoothSettingsClick = onOpenBluetoothSettingsClick,
                            onVolumePercentChange = onVolumePercentChange,
                            onToggleVolumeMute = onToggleVolumeMute,
                            onMediaPlayPause = onMediaPlayPause,
                            onMediaNext = onMediaNext,
                            onOpenMusicSources = onOpenMusicSources
                        )

                        // Notification Centre Tabs (Active, Priority, History, Preferences)
                        NotificationPanelTabsRow(
                            selectedTab = selectedTab,
                            activeCount = state.count,
                            priorityCount = state.priorityCount,
                            historyCount = state.history.size,
                            onSelectTab = { selectedTab = it }
                        )

                        // Quick Filter Bar on Active / Priority tabs
                        if ((selectedTab == NotificationPanelTab.ACTIVE || selectedTab == NotificationPanelTab.PRIORITY) &&
                            (state.hasNotificationAccess || state.visibleNotifications.isNotEmpty())
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        playUiClick()
                                        onToggleHideSensitive(!state.hideSensitivePreviews)
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (state.hideSensitivePreviews) palette.accent else palette.borderSubtle
                                    ),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (state.hideSensitivePreviews) {
                                            palette.accentContainer
                                        } else {
                                            Color.Transparent
                                        },
                                        contentColor = palette.notificationTextPrimary
                                    ),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("notification_privacy_toggle_button")
                                ) {
                                    Icon(
                                        imageVector = if (state.hideSensitivePreviews) {
                                            AutoDeckKiaNavGlyphs.visibility(visible = false)
                                        } else {
                                            AutoDeckKiaNavGlyphs.visibility(visible = true)
                                        },
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = stringResource(
                                            if (state.hideSensitivePreviews) {
                                                R.string.notifications_privacy_hidden
                                            } else {
                                                R.string.notifications_privacy_visible
                                            }
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        playUiClick()
                                        showAppFilterDialog = true
                                    },
                                    border = BorderStroke(1.dp, palette.borderSubtle),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = palette.notificationTextPrimary
                                    ),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("notification_filter_apps_button")
                                ) {
                                    Icon(
                                        imageVector = AutoDeckKiaNavGlyphs.tune(),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = stringResource(R.string.notifications_filter_apps),
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1
                                    )
                                }

                                Spacer(modifier = Modifier.weight(1f))

                                if (state.visibleNotifications.any { it.isClearable }) {
                                    TextButton(
                                        onClick = {
                                            playUiClick()
                                            onClearAll()
                                        },
                                        colors = ButtonDefaults.textButtonColors(
                                            contentColor = palette.accent
                                        ),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.testTag("notification_clear_all_button")
                                    ) {
                                        Icon(
                                            imageVector = AutoDeckKiaNavGlyphs.delete(),
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = stringResource(R.string.notifications_clear_all),
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = palette.borderSubtle)

                        // Body Content by Tab
                        when (selectedTab) {
                            NotificationPanelTab.ACTIVE -> {
                                when {
                                    !state.hasNotificationAccess && state.visibleNotifications.isEmpty() -> {
                                        Box(modifier = Modifier.weight(1f)) {
                                            NotificationPermissionRequiredCard(
                                                onOpenSettings = {
                                                    playUiClick()
                                                    onOpenNotificationAccessSettings()
                                                }
                                            )
                                        }
                                    }

                                    state.visibleNotifications.isEmpty() -> {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxWidth(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier.padding(20.dp)
                                            ) {
                                                Icon(
                                                    imageVector = AutoDeckKiaVehicleMediaGlyphs.bell(muted = true),
                                                    contentDescription = null,
                                                    tint = palette.notificationTextSecondary.copy(alpha = 0.7f),
                                                    modifier = Modifier.size(38.dp)
                                                )
                                                Text(
                                                    text = stringResource(R.string.notifications_empty_title),
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = palette.notificationTextPrimary
                                                )
                                                Text(
                                                    text = stringResource(R.string.notifications_empty_detail),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = palette.notificationTextSecondary,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        }
                                    }

                                    else -> {
                                        val context = LocalContext.current
                                        val hiddenText = stringResource(R.string.notifications_sensitive_hidden_text)
                                        LazyColumn(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxWidth()
                                                .testTag("notification_list"),
                                            verticalArrangement = Arrangement.spacedBy(10.dp),
                                            contentPadding = PaddingValues(bottom = 8.dp)
                                        ) {
                                            if (!state.hasNotificationAccess) {
                                                item(key = "compact_access_banner") {
                                                    NotificationCompactAccessBanner(
                                                        onOpenSettings = {
                                                            playUiClick()
                                                            onOpenNotificationAccessSettings()
                                                        }
                                                    )
                                                }
                                            }
                                            items(
                                                items = state.visibleNotifications,
                                                key = { it.key }
                                            ) { item ->
                                                val appIcon = remember(item.packageName, item.isInternalAutoDeck) {
                                                    if (item.isInternalAutoDeck) {
                                                        null
                                                    } else {
                                                        runCatching {
                                                            context.packageManager.getApplicationIcon(item.packageName)
                                                        }.getOrNull()
                                                    }
                                                }
                                                SmartNotificationCardEnhanced(
                                                    item = item,
                                                    appIcon = appIcon,
                                                    previewText = SmartNotificationEngine.resolveMessagePreview(
                                                        item = item,
                                                        hideSensitivePreviews = state.hideSensitivePreviews,
                                                        hiddenPlaceholder = hiddenText
                                                    ),
                                                    timeLabel = SmartNotificationEngine.formatNotificationTime(item.postTimeMs),
                                                    onClear = {
                                                        playUiClick()
                                                        onClearOne(item.key)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            NotificationPanelTab.PRIORITY -> {
                                val priorityItems = remember(state.visibleNotifications) {
                                    state.visibleNotifications.filter { it.priority == NotificationPriority.HIGH }
                                }
                                if (priorityItems.isEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        NotificationEmptyPriorityBox()
                                    }
                                } else {
                                    val context = LocalContext.current
                                    val hiddenText = stringResource(R.string.notifications_sensitive_hidden_text)
                                    LazyColumn(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth()
                                            .testTag("notification_priority_list"),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                        contentPadding = PaddingValues(bottom = 8.dp)
                                    ) {
                                        items(items = priorityItems, key = { it.key }) { item ->
                                            val appIcon = remember(item.packageName, item.isInternalAutoDeck) {
                                                if (item.isInternalAutoDeck) {
                                                    null
                                                } else {
                                                    runCatching {
                                                        context.packageManager.getApplicationIcon(item.packageName)
                                                    }.getOrNull()
                                                }
                                            }
                                            SmartNotificationCardEnhanced(
                                                item = item,
                                                appIcon = appIcon,
                                                previewText = SmartNotificationEngine.resolveMessagePreview(
                                                    item = item,
                                                    hideSensitivePreviews = state.hideSensitivePreviews,
                                                    hiddenPlaceholder = hiddenText
                                                ),
                                                timeLabel = SmartNotificationEngine.formatNotificationTime(item.postTimeMs),
                                                onClear = {
                                                    playUiClick()
                                                    onClearOne(item.key)
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            NotificationPanelTab.HISTORY -> {
                                NotificationHistoryTabContent(
                                    history = state.history,
                                    onClearHistory = onClearHistory,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            NotificationPanelTab.PREFS -> {
                                NotificationPreferencesTabContent(
                                    state = state,
                                    onToggleCategoryEnabled = onToggleCategoryEnabled,
                                    onToggleHideSensitive = onToggleHideSensitive,
                                    onOpenAppFilter = { showAppFilterDialog = true },
                                    onRequestPostNotificationsPermission = onRequestPostNotificationsPermission,
                                    onOpenNotificationAccessSettings = onOpenNotificationAccessSettings,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // On-device privacy footer
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.shield(),
                                contentDescription = null,
                                tint = palette.notificationTextSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = stringResource(R.string.notifications_local_privacy_note),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = palette.notificationTextSecondary,
                                maxLines = 2
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAppFilterDialog) {
        NotificationAppFilterDialog(
            installedApps = installedApps,
            allowAllApps = state.allowAllApps,
            allowedPackages = state.allowedPackages,
            onDismiss = { showAppFilterDialog = false },
            onSave = { allowAll, selected ->
                onUpdateAppFilter(allowAll, selected)
                showAppFilterDialog = false
            }
        )
    }
}

@Composable
private fun SmartQuickControlsSection(
    systemStatus: SystemStatusState,
    brightnessState: BrightnessUiState,
    volumeState: VolumeUiState,
    usbStorageCount: Int,
    mediaState: MediaUiState,
    onBrightnessPercentChange: (Int) -> Unit,
    onRequestWriteSettings: () -> Unit,
    onToggleWifiClick: () -> Unit,
    onOpenHotspotSettingsClick: () -> Unit,
    onOpenBluetoothSettingsClick: () -> Unit,
    onVolumePercentChange: (Int) -> Unit,
    onToggleVolumeMute: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onOpenMusicSources: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Surface(
        color = palette.notificationCardBg,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("quick_controls_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top Status Strip: Live Time & Date + Battery/AC + USB indicator
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = listOf(systemStatus.formattedTime, systemStatus.formattedDate)
                        .filter { it.isNotBlank() }
                        .joinToString(" • ")
                        .ifBlank { stringResource(R.string.quick_controls_title) },
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.notificationTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val usbLabel = if (usbStorageCount > 0) {
                        stringResource(R.string.quick_usb_connected, usbStorageCount.toString())
                    } else {
                        stringResource(R.string.quick_usb_none)
                    }
                    QuickStatusBadge(
                        icon = AutoDeckKiaVehicleMediaGlyphs.usb(),
                        label = usbLabel,
                        active = usbStorageCount > 0,
                        testTag = "quick_usb_status_badge"
                    )

                    val batteryIcon = when {
                        !systemStatus.isBatteryPresent -> AutoDeckKiaNavGlyphs.power()
                        systemStatus.isBatteryCharging -> AutoDeckKiaVehicleMediaGlyphs.battery()
                        else -> AutoDeckKiaVehicleMediaGlyphs.battery()
                    }
                    val batteryText = when {
                        !systemStatus.isBatteryPresent -> stringResource(R.string.quick_power_ac)
                        systemStatus.isBatteryCharging -> stringResource(R.string.quick_battery_charging, systemStatus.batteryPercent)
                        else -> stringResource(R.string.quick_battery_percent, systemStatus.batteryPercent)
                    }
                    QuickStatusBadge(
                        icon = batteryIcon,
                        label = batteryText,
                        active = !systemStatus.isBatteryPresent || systemStatus.batteryPercent > 20,
                        testTag = "quick_battery_status_badge"
                    )
                }
            }

            // Quick Connectivity Chips: Wi-Fi | Bluetooth | Hotspot
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickTileChip(
                    icon = AutoDeckKiaVehicleMediaGlyphs.wifi(connected = systemStatus.isWifiConnected || systemStatus.isWifiEnabled),
                    label = systemStatus.wifiSsid.ifBlank { stringResource(R.string.quick_wifi_label) },
                    active = systemStatus.isWifiConnected || systemStatus.isWifiEnabled,
                    onClick = {
                        playUiClick()
                        onToggleWifiClick()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_wifi_chip")
                )
                QuickTileChip(
                    icon = AutoDeckKiaVehicleMediaGlyphs.bluetooth(connected = systemStatus.isBluetoothConnected || systemStatus.isBluetoothEnabled),
                    label = stringResource(R.string.quick_bluetooth_label),
                    active = systemStatus.isBluetoothConnected || systemStatus.isBluetoothEnabled,
                    onClick = {
                        playUiClick()
                        onOpenBluetoothSettingsClick()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_bluetooth_chip")
                )
                QuickTileChip(
                    icon = AutoDeckKiaVehicleMediaGlyphs.hotspot(active = systemStatus.isHotspotEnabled),
                    label = stringResource(R.string.quick_hotspot_label),
                    active = systemStatus.isHotspotEnabled,
                    onClick = {
                        playUiClick()
                        onOpenHotspotSettingsClick()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_hotspot_chip")
                )
            }

            // Brightness Slider
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.sun(),
                    contentDescription = stringResource(R.string.quick_brightness_label),
                    tint = palette.accent,
                    modifier = Modifier.size(18.dp)
                )
                Slider(
                    value = brightnessState.percent.toFloat(),
                    onValueChange = { onBrightnessPercentChange(it.roundToInt().coerceIn(5, 100)) },
                    valueRange = 5f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.accent,
                        activeTrackColor = palette.accent,
                        inactiveTrackColor = palette.sliderTrackBg
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(28.dp)
                        .testTag("quick_brightness_slider")
                )
                Text(
                    text = "${brightnessState.percent}%",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = palette.notificationTextSecondary
                )
                if (!brightnessState.canWriteSystemSettings) {
                    TextButton(
                        onClick = {
                            playUiClick()
                            onRequestWriteSettings()
                        },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                        modifier = Modifier.testTag("quick_brightness_permission_button")
                    ) {
                        Text(
                            text = stringResource(R.string.quick_brightness_allow),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accent
                        )
                    }
                }
            }

            // Media Volume Slider
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = {
                        playUiClick()
                        onToggleVolumeMute()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("quick_volume_mute_button")
                ) {
                    Icon(
                        imageVector = if (volumeState.isMuted) {
                            AutoDeckKiaVehicleMediaGlyphs.volume(muted = true)
                        } else {
                            AutoDeckKiaVehicleMediaGlyphs.volume(muted = false)
                        },
                        contentDescription = stringResource(R.string.quick_volume_label),
                        tint = if (volumeState.isMuted) palette.errorCoral else palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Slider(
                    value = volumeState.volumePercent.toFloat(),
                    onValueChange = { onVolumePercentChange(it.roundToInt().coerceIn(0, 100)) },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.accent,
                        activeTrackColor = palette.accent,
                        inactiveTrackColor = palette.sliderTrackBg
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(28.dp)
                        .testTag("quick_volume_slider")
                )
                Text(
                    text = "${volumeState.volumePercent}%",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = palette.notificationTextSecondary
                )
            }

            // Mini Music Transport Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.panelElevated.copy(alpha = 0.65f))
                    .border(1.dp, palette.borderSubtle, RoundedCornerShape(10.dp))
                    .clickable {
                        playUiClick()
                        onOpenMusicSources()
                    }
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .testTag("quick_music_mini_bar"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.musicNote(),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = mediaState.trackTitle.ifBlank { stringResource(R.string.music_no_track_selected) },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.notificationTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (mediaState.artistName.isNotBlank()) {
                        Text(
                            text = mediaState.artistName,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.notificationTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = {
                        playUiClick()
                        onMediaPlayPause()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("quick_music_play_pause_button")
                ) {
                    Icon(
                        imageVector = if (mediaState.isPlaying) {
                            AutoDeckKiaVehicleMediaGlyphs.pause()
                        } else {
                            AutoDeckKiaVehicleMediaGlyphs.play()
                        },
                        contentDescription = stringResource(R.string.cd_play_pause),
                        tint = palette.notificationTextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = {
                        playUiClick()
                        onMediaNext()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("quick_music_next_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.skipNext(),
                        contentDescription = stringResource(R.string.cd_next_track),
                        tint = palette.notificationTextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickStatusBadge(
    icon: ImageVector,
    label: String,
    active: Boolean,
    testTag: String
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(
                if (active) palette.accentContainer.copy(alpha = 0.65f) else palette.panelElevated.copy(alpha = 0.65f)
            )
            .padding(horizontal = 7.dp, vertical = 3.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) palette.accent else palette.notificationTextSecondary,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = palette.notificationTextPrimary,
            maxLines = 1
        )
    }
}

@Composable
private fun QuickTileChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        onClick = onClick,
        color = if (active) palette.accentContainer else palette.panelElevated.copy(alpha = 0.7f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (active) palette.accent else palette.borderSubtle),
        modifier = modifier.minimumInteractiveComponentSize()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) palette.accent else palette.notificationTextSecondary,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.notificationTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SmartNotificationCard(
    item: SmartNotificationItem,
    appIcon: Drawable?,
    previewText: String,
    timeLabel: String,
    onClear: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.notificationCardBg)
            .border(1.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
            .padding(12.dp)
            .testTag("notification_card_${item.packageName}"),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        StyledAppIcon(
            drawable = appIcon,
            contentDescription = item.appName,
            modifier = Modifier.size(38.dp)
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.appName,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (timeLabel.isNotBlank()) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.notificationTextSecondary
                    )
                }
            }
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.notificationTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (previewText.isNotBlank()) {
                Text(
                    text = previewText,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.notificationTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (item.isClearable) {
            IconButton(
                onClick = onClear,
                modifier = Modifier
                    .size(36.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("notification_clear_item_button")
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.close(),
                    contentDescription = stringResource(R.string.notifications_clear_one),
                    tint = palette.notificationTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun NotificationPermissionRequiredCard(
    onOpenSettings: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.notificationCardBg)
            .border(1.dp, palette.accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = AutoDeckKiaNavGlyphs.shield(),
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = stringResource(R.string.notifications_permission_title),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.notificationTextPrimary
            )
        }
        Text(
            text = stringResource(R.string.notifications_permission_explanation),
            style = MaterialTheme.typography.bodySmall,
            color = palette.notificationTextSecondary
        )
        Button(
            onClick = onOpenSettings,
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.accent,
                contentColor = palette.onAccent
            ),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("notification_grant_access_button")
        ) {
            Icon(AutoDeckKiaNavGlyphs.settings(), contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.notifications_open_access_settings))
        }
    }
}

@Composable
fun NotificationAppFilterDialog(
    installedApps: List<InstalledApp>,
    allowAllApps: Boolean,
    allowedPackages: Set<String>,
    onDismiss: () -> Unit,
    onSave: (allowAll: Boolean, allowedPackages: Set<String>) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    var draftAllowAll by remember(allowAllApps) { mutableStateOf(allowAllApps) }
    var draftSelected by remember(allowedPackages, installedApps) {
        mutableStateOf(
            if (allowedPackages.isEmpty() && allowAllApps) {
                installedApps.map { it.packageName }.toSet()
            } else {
                allowedPackages
            }
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = palette.panelMid,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, palette.borderSubtle),
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .fillMaxHeight(0.84f)
                .testTag("notification_app_filter_dialog")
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
                        text = stringResource(R.string.notifications_filter_dialog_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(AutoDeckKiaNavGlyphs.close(), contentDescription = null, tint = palette.textSecondary)
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.panelElevated)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.notifications_allow_all_apps),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = stringResource(R.string.notifications_allow_all_apps_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                    Switch(
                        checked = draftAllowAll,
                        onCheckedChange = {
                            playUiClick()
                            draftAllowAll = it
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = palette.onAccent,
                            checkedTrackColor = palette.accent,
                            uncheckedThumbColor = palette.textSecondary,
                            uncheckedTrackColor = palette.panelMid
                        )
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(installedApps, key = { it.uniqueKey }) { app ->
                        val checked = draftAllowAll || app.packageName in draftSelected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.panelElevated.copy(alpha = if (draftAllowAll) 0.35f else 0.72f))
                                .clickable(enabled = !draftAllowAll) {
                                    playUiClick()
                                    draftSelected = if (app.packageName in draftSelected) {
                                        draftSelected - app.packageName
                                    } else {
                                        draftSelected + app.packageName
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            StyledAppIcon(
                                drawable = app.icon,
                                contentDescription = app.label,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Checkbox(
                                checked = checked,
                                enabled = !draftAllowAll,
                                onCheckedChange = { isChecked ->
                                    playUiClick()
                                    draftSelected = if (isChecked) {
                                        draftSelected + app.packageName
                                    } else {
                                        draftSelected - app.packageName
                                    }
                                },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = palette.accent,
                                    checkmarkColor = palette.onAccent,
                                    uncheckedColor = palette.textSecondary
                                )
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary)
                    ) {
                        Text(stringResource(R.string.theme_action_cancel))
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Button(
                        onClick = {
                            playUiClick()
                            onSave(draftAllowAll, draftSelected)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        )
                    ) {
                        Text(stringResource(R.string.theme_action_apply))
                    }
                }
            }
        }
    }
}
