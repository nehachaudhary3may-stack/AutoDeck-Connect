package com.example.ui.notifications

import android.graphics.drawable.Drawable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.notifications.NotificationHistoryEntry
import com.example.notifications.NotificationPriority
import com.example.notifications.NotificationSourceCategory
import com.example.notifications.SmartNotificationEngine
import com.example.notifications.SmartNotificationItem
import com.example.notifications.SmartNotificationUiState
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.StyledAppIcon
import com.example.ui.theme.LocalAutoDeckTheme

enum class NotificationPanelTab(val tagSuffix: String) {
    ACTIVE("active"),
    PRIORITY("priority"),
    HISTORY("history"),
    PREFS("prefs")
}

fun categoryLabelRes(category: NotificationSourceCategory): Int = when (category) {
    NotificationSourceCategory.DOCUMENT -> R.string.notifications_cat_document
    NotificationSourceCategory.MAINTENANCE -> R.string.notifications_cat_maintenance
    NotificationSourceCategory.CONNECTIVITY -> R.string.notifications_cat_connectivity
    NotificationSourceCategory.MUSIC -> R.string.notifications_cat_music
    NotificationSourceCategory.SYSTEM -> R.string.notifications_cat_system
    NotificationSourceCategory.APP -> R.string.notifications_cat_app
}

fun categoryIconVector(category: NotificationSourceCategory): ImageVector = when (category) {
    NotificationSourceCategory.DOCUMENT -> AutoDeckKiaVehicleMediaGlyphs.car()
    NotificationSourceCategory.MAINTENANCE -> AutoDeckKiaVehicleMediaGlyphs.wrench()
    NotificationSourceCategory.CONNECTIVITY -> AutoDeckKiaVehicleMediaGlyphs.bluetooth()
    NotificationSourceCategory.MUSIC -> AutoDeckKiaVehicleMediaGlyphs.musicNote()
    NotificationSourceCategory.SYSTEM -> AutoDeckKiaNavGlyphs.settings()
    NotificationSourceCategory.APP -> AutoDeckKiaNavGlyphs.gridApps()
}

@Composable
fun NotificationPanelTabsRow(
    selectedTab: NotificationPanelTab,
    activeCount: Int,
    priorityCount: Int,
    historyCount: Int,
    onSelectTab: (NotificationPanelTab) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    val tabs = listOf(
        NotificationPanelTab.ACTIVE to if (activeCount > 0) {
            "${stringResource(R.string.notifications_tab_active)} ($activeCount)"
        } else {
            stringResource(R.string.notifications_tab_active)
        },
        NotificationPanelTab.PRIORITY to if (priorityCount > 0) {
            "${stringResource(R.string.notifications_tab_priority)} ($priorityCount)"
        } else {
            stringResource(R.string.notifications_tab_priority)
        },
        NotificationPanelTab.HISTORY to if (historyCount > 0) {
            "${stringResource(R.string.notifications_tab_history)} ($historyCount)"
        } else {
            stringResource(R.string.notifications_tab_history)
        },
        NotificationPanelTab.PREFS to stringResource(R.string.notifications_tab_prefs)
    )

    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items(tabs, key = { it.first.name }) { (tab, label) ->
            val isSelected = selectedTab == tab
            Surface(
                onClick = {
                    playUiClick()
                    onSelectTab(tab)
                },
                shape = RoundedCornerShape(10.dp),
                color = if (isSelected) palette.accentContainer else palette.notificationCardBg,
                border = BorderStroke(1.dp, if (isSelected) palette.accent else palette.borderSubtle),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("notification_tab_${tab.tagSuffix}")
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (isSelected) palette.accent else palette.notificationTextPrimary,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                )
            }
        }
    }
}

@Composable
fun NotificationCompactAccessBanner(
    onOpenSettings: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.accentContainer.copy(alpha = 0.55f))
            .border(1.dp, palette.accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .clickable(onClick = onOpenSettings)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("notification_grant_access_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = AutoDeckKiaVehicleMediaGlyphs.bell(muted = false),
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = stringResource(R.string.notifications_access_banner_compact),
            style = MaterialTheme.typography.labelSmall,
            color = palette.notificationTextPrimary,
            maxLines = 2,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = stringResource(R.string.quick_brightness_allow),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = palette.accent
        )
    }
}

@Composable
fun SmartNotificationCardEnhanced(
    item: SmartNotificationItem,
    appIcon: Drawable?,
    previewText: String,
    timeLabel: String,
    onClear: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val isHighPriority = item.priority == NotificationPriority.HIGH
    val borderColor = if (isHighPriority) palette.errorCoral.copy(alpha = 0.72f) else palette.borderSubtle

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.notificationCardBg)
            .border(if (isHighPriority) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(14.dp))
            .padding(12.dp)
            .testTag("notification_card_${item.packageName}"),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        if (item.isInternalAutoDeck) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(
                        if (isHighPriority) palette.errorCoral.copy(alpha = 0.16f) else palette.accentContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = categoryIconVector(item.sourceCategory),
                    contentDescription = item.appName,
                    tint = if (isHighPriority) palette.errorCoral else palette.accent,
                    modifier = Modifier.size(21.dp)
                )
            }
        } else {
            StyledAppIcon(
                drawable = appIcon,
                contentDescription = item.appName,
                modifier = Modifier.size(38.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = item.appName,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isHighPriority) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(palette.errorCoral.copy(alpha = 0.2f))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.warning(),
                                contentDescription = null,
                                tint = palette.errorCoral,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = stringResource(R.string.notifications_priority_badge),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = palette.errorCoral
                            )
                        }
                    }
                }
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
fun NotificationHistoryTabContent(
    history: List<NotificationHistoryEntry>,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (history.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = {
                        playUiClick()
                        onClearHistory()
                    },
                    modifier = Modifier.testTag("notification_clear_history_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.delete(),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.notifications_clear_history),
                        color = palette.accent,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }

        if (history.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(18.dp)
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.history(),
                        contentDescription = null,
                        tint = palette.notificationTextSecondary.copy(alpha = 0.7f),
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        text = stringResource(R.string.notifications_history_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.notificationTextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("notification_history_list"),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 8.dp)
            ) {
                items(history, key = { "${it.dedupKey}_${it.timestampMs}" }) { entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.notificationCardBg)
                            .border(1.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = categoryIconVector(entry.category),
                            contentDescription = null,
                            tint = if (entry.priority == NotificationPriority.HIGH) palette.errorCoral else palette.accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${stringResource(categoryLabelRes(entry.category))} • ${entry.appName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = SmartNotificationEngine.formatNotificationTime(entry.timestampMs),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = palette.notificationTextSecondary
                                )
                            }
                            Text(
                                text = entry.title,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.notificationTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (entry.message.isNotBlank()) {
                                Text(
                                    text = entry.message,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.notificationTextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationPreferencesTabContent(
    state: SmartNotificationUiState,
    onToggleCategoryEnabled: (NotificationSourceCategory, Boolean) -> Unit,
    onToggleHideSensitive: (Boolean) -> Unit,
    onOpenAppFilter: () -> Unit,
    onRequestPostNotificationsPermission: () -> Unit,
    onOpenNotificationAccessSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .testTag("notification_prefs_tab_content"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.notifications_prefs_categories_title),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = palette.notificationTextPrimary
        )

        NotificationSourceCategory.entries.forEach { category ->
            val enabled = state.categoryPreferences.isEnabled(category)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.notificationCardBg)
                    .border(1.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = categoryIconVector(category),
                        contentDescription = null,
                        tint = if (enabled) palette.accent else palette.notificationTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(categoryLabelRes(category)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.notificationTextPrimary
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = {
                        playUiClick()
                        onToggleCategoryEnabled(category, it)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = palette.onAccent,
                        checkedTrackColor = palette.accent
                    ),
                    modifier = Modifier.testTag("notif_pref_cat_${category.key}")
                )
            }
        }

        // Sensitive previews toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.notificationCardBg)
                .border(1.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.notifications_privacy_hidden),
                style = MaterialTheme.typography.bodySmall,
                color = palette.notificationTextPrimary,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = state.hideSensitivePreviews,
                onCheckedChange = {
                    playUiClick()
                    onToggleHideSensitive(it)
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = palette.onAccent,
                    checkedTrackColor = palette.accent
                ),
                modifier = Modifier.testTag("notif_pref_privacy_switch")
            )
        }

        // App filter picker button
        OutlinedButton(
            onClick = {
                playUiClick()
                onOpenAppFilter()
            },
            border = BorderStroke(1.dp, palette.borderSubtle),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.notificationTextPrimary),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("notif_pref_app_filter_button")
        ) {
            Icon(AutoDeckKiaNavGlyphs.tune(), contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.notifications_filter_dialog_title))
        }

        // Android POST_NOTIFICATIONS & Listener Access card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.notificationCardBg)
                .border(1.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.shield(),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.notifications_prefs_post_perm_title),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.notificationTextPrimary
                    )
                    Text(
                        text = stringResource(
                            if (state.hasPostNotificationsPermission) {
                                R.string.notifications_prefs_post_perm_granted
                            } else {
                                R.string.notifications_prefs_post_perm_missing
                            }
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.notificationTextSecondary
                    )
                }
            }
            if (!state.hasPostNotificationsPermission) {
                Button(
                    onClick = {
                        playUiClick()
                        onRequestPostNotificationsPermission()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("notif_req_post_perm_button")
                ) {
                    Text(stringResource(R.string.notifications_prefs_grant_post_perm))
                }
            }
            OutlinedButton(
                onClick = {
                    playUiClick()
                    onOpenNotificationAccessSettings()
                },
                border = BorderStroke(1.dp, palette.borderSubtle),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.notificationTextPrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("notif_pref_access_settings_button")
            ) {
                Text(stringResource(R.string.notifications_open_access_settings))
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
fun NotificationEmptyPriorityBox() {
    val palette = LocalAutoDeckTheme.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(20.dp)
    ) {
        Icon(
            imageVector = AutoDeckKiaVehicleMediaGlyphs.bell(muted = true),
            contentDescription = null,
            tint = palette.notificationTextSecondary.copy(alpha = 0.7f),
            modifier = Modifier.size(34.dp)
        )
        Text(
            text = stringResource(R.string.notifications_no_priority_title),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = palette.notificationTextPrimary
        )
        Text(
            text = stringResource(R.string.notifications_no_priority_detail),
            style = MaterialTheme.typography.bodySmall,
            color = palette.notificationTextSecondary,
            textAlign = TextAlign.Center
        )
    }
}
