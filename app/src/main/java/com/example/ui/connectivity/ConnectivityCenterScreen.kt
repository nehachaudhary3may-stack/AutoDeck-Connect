package com.example.ui.connectivity

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.connectivity.ActiveCallState
import com.example.connectivity.BluetoothConnectivityState
import com.example.connectivity.ConnectivitySection
import com.example.connectivity.ContactsUiState
import com.example.connectivity.PhoneContact
import com.example.connectivity.RecentCallEntry
import com.example.connectivity.RecentCallsUiState
import com.example.media.MediaUiState
import com.example.system.LocalUiSoundFeedback
import com.example.system.SystemStatusState
import com.example.ui.components.OemHomeTileEmblem
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.components.OemPanelCard
import com.example.ui.components.OemVerticalHairline
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground

/**
 * AutoDeck 2.0 Native Bluetooth & Phone Connectivity Center.
 *
 * Replaces the stock system Bluetooth/Phone screens with a factory-style OEM infotainment hub:
 * - Connectivity Dashboard featuring four prominent shortcuts: Bluetooth, Phone, Contacts, Recent Calls
 *   plus live Bluetooth A2DP Music playback controls.
 * - Full Bluetooth Device Manager (discovery, pair, connect, disconnect, forget, reconnect).
 * - Native Automotive Phone Dialer with oversized touchscreen keypad and Quick-Dial Favorites.
 * - Permission-gated Contacts and Recent Calls directories.
 */
@Composable
fun ConnectivityCenterScreen(
    initialSection: ConnectivitySection,
    systemStatus: SystemStatusState,
    btState: BluetoothConnectivityState,
    mediaState: MediaUiState,
    contactsState: ContactsUiState,
    recentCallsState: RecentCallsUiState,
    activeCallState: ActiveCallState,
    hasPhonePermission: Boolean,
    onBack: () -> Unit,
    onSectionEntered: (ConnectivitySection) -> Unit,
    onToggleBluetooth: (Boolean) -> Unit,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onPairDevice: (String) -> Unit,
    onConnectDevice: (String) -> Unit,
    onDisconnectDevice: (String) -> Unit,
    onForgetDevice: (String) -> Unit,
    onCancelReconnect: () -> Unit,
    onRequestBluetoothPermissions: () -> Unit,
    onOpenSystemBluetooth: () -> Unit,
    onOpenVendorBluetoothApp: (String) -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaPrevious: () -> Unit,
    onMediaNext: () -> Unit,
    onConfigureMediaAccess: () -> Unit,
    onPlaceCall: (number: String, displayName: String?) -> Unit,
    onRequestPhonePermissions: () -> Unit,
    onReturnToActiveCall: () -> Unit,
    onContactsSearchChange: (String) -> Unit,
    onContactsFavoritesOnlyChange: (Boolean) -> Unit,
    onRequestContactsPermission: () -> Unit,
    onRefreshContacts: () -> Unit,
    onCallContact: (PhoneContact) -> Unit,
    onRecentsMissedOnlyChange: (Boolean) -> Unit,
    onRequestCallLogPermission: () -> Unit,
    onRefreshRecents: () -> Unit,
    onCallRecentEntry: (RecentCallEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    var activeSection by rememberSaveable(initialSection) { mutableStateOf(initialSection) }

    LaunchedEffect(activeSection) {
        onSectionEntered(activeSection)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.backgroundTop, palette.backgroundBottom)
                )
            )
            .testTag("connectivity_center_screen")
    ) {
        ThemeDecorativeBackground(palette = palette)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top OEM Connectivity Header
            ConnectivityHeaderBar(
                systemStatus = systemStatus,
                btState = btState,
                onBack = onBack
            )

            OemHorizontalAccentDivider()

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                val isWide = maxWidth >= 760.dp

                val mainWorkspace: @Composable (Modifier) -> Unit = { paneMod ->
                    Box(modifier = paneMod) {
                        when (activeSection) {
                            ConnectivitySection.DASHBOARD -> {
                                ConnectivityDashboardView(
                                    btState = btState,
                                    mediaState = mediaState,
                                    contactsState = contactsState,
                                    recentCallsState = recentCallsState,
                                    isWideLayout = isWide,
                                    onSelectSection = { activeSection = it },
                                    onMediaPlayPause = onMediaPlayPause,
                                    onMediaPrevious = onMediaPrevious,
                                    onMediaNext = onMediaNext,
                                    onConfigureMediaAccess = onConfigureMediaAccess
                                )
                            }

                            ConnectivitySection.BLUETOOTH -> {
                                BluetoothDeviceManagerPane(
                                    btState = btState,
                                    mediaState = mediaState,
                                    isWideLayout = isWide,
                                    onToggleBluetooth = onToggleBluetooth,
                                    onStartScan = onStartScan,
                                    onStopScan = onStopScan,
                                    onPairDevice = onPairDevice,
                                    onConnectDevice = onConnectDevice,
                                    onDisconnectDevice = onDisconnectDevice,
                                    onForgetDevice = onForgetDevice,
                                    onCancelReconnect = onCancelReconnect,
                                    onRequestBluetoothPermissions = onRequestBluetoothPermissions,
                                    onOpenSystemBluetooth = onOpenSystemBluetooth,
                                    onOpenVendorBluetoothApp = onOpenVendorBluetoothApp,
                                    onMediaPlayPause = onMediaPlayPause,
                                    onMediaPrevious = onMediaPrevious,
                                    onMediaNext = onMediaNext,
                                    onConfigureMediaAccess = onConfigureMediaAccess
                                )
                            }

                            ConnectivitySection.PHONE -> {
                                NativeDialerPane(
                                    btState = btState,
                                    contactsState = contactsState,
                                    activeCallState = activeCallState,
                                    hasPhonePermission = hasPhonePermission,
                                    isWideLayout = isWide,
                                    onPlaceCall = onPlaceCall,
                                    onRequestPhonePermissions = onRequestPhonePermissions,
                                    onReturnToActiveCall = onReturnToActiveCall,
                                    onOpenBluetoothTab = { activeSection = ConnectivitySection.BLUETOOTH }
                                )
                            }

                            ConnectivitySection.CONTACTS -> {
                                ContactsPane(
                                    state = contactsState,
                                    onSearchQueryChange = onContactsSearchChange,
                                    onFavoritesOnlyChange = onContactsFavoritesOnlyChange,
                                    onRequestContactsPermission = onRequestContactsPermission,
                                    onRefreshContacts = onRefreshContacts,
                                    onCallContact = onCallContact
                                )
                            }

                            ConnectivitySection.RECENT_CALLS -> {
                                RecentCallsPane(
                                    state = recentCallsState,
                                    onMissedOnlyChange = onRecentsMissedOnlyChange,
                                    onRequestCallLogPermission = onRequestCallLogPermission,
                                    onRefreshRecents = onRefreshRecents,
                                    onCallEntry = onCallRecentEntry
                                )
                            }
                        }
                    }
                }

                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        ConnectivityNavRail(
                            activeSection = activeSection,
                            onSelect = { section ->
                                playUiClick()
                                activeSection = section
                            },
                            modifier = Modifier
                                .width(156.dp)
                                .fillMaxHeight()
                        )
                        mainWorkspace(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ConnectivityCompactTabs(
                            activeSection = activeSection,
                            onSelect = { section ->
                                playUiClick()
                                activeSection = section
                            }
                        )
                        mainWorkspace(
                            Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectivityHeaderBar(
    systemStatus: SystemStatusState,
    btState: BluetoothConnectivityState,
    onBack: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconButton(
                onClick = {
                    playUiClick()
                    onBack()
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(palette.panelElevated.copy(alpha = 0.72f))
                    .border(1.dp, palette.borderSubtle, CircleShape)
                    .testTag("connectivity_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = palette.iconPrimary
                )
            }

            Column {
                Text(
                    text = stringResource(R.string.connectivity_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
                Text(
                    text = stringResource(R.string.connectivity_safety_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val isConnected = btState.connectedDevice != null
            val pillColor = when {
                isConnected -> Color(0xFF4CD97B)
                btState.isEnabled -> palette.accent
                else -> palette.textSecondary
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(pillColor.copy(alpha = 0.14f))
                    .border(1.dp, pillColor.copy(alpha = 0.42f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("connectivity_header_status_pill"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = when {
                        !btState.isEnabled -> Icons.Rounded.BluetoothDisabled
                        isConnected -> Icons.Rounded.BluetoothConnected
                        else -> Icons.Rounded.Bluetooth
                    },
                    contentDescription = null,
                    tint = pillColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = btState.connectedDevice?.displayName
                        ?: if (btState.isEnabled) {
                            stringResource(R.string.connectivity_status_not_connected)
                        } else {
                            stringResource(R.string.connectivity_status_bt_off)
                        },
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            OemVerticalHairline(height = 22.dp)

            Text(
                text = systemStatus.formattedTime.ifBlank { "--:--" },
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.Medium
                ),
                color = palette.textPrimary
            )
        }
    }
}

@Composable
private fun ConnectivityNavRail(
    activeSection: ConnectivitySection,
    onSelect: (ConnectivitySection) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current

    OemPanelCard(
        modifier = modifier.testTag("connectivity_nav_rail"),
        cornerRadius = 18.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val items = listOf(
                Triple(ConnectivitySection.DASHBOARD, R.string.connectivity_tab_overview, Icons.Rounded.Dashboard),
                Triple(ConnectivitySection.BLUETOOTH, R.string.connectivity_tab_bluetooth, Icons.Rounded.Bluetooth),
                Triple(ConnectivitySection.PHONE, R.string.connectivity_tab_phone, Icons.Rounded.Call),
                Triple(ConnectivitySection.CONTACTS, R.string.connectivity_tab_contacts, Icons.Rounded.Contacts),
                Triple(ConnectivitySection.RECENT_CALLS, R.string.connectivity_tab_recents, Icons.Rounded.History)
            )
            items.forEach { (section, labelRes, icon) ->
                val selected = activeSection == section
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(
                            if (selected) palette.accent.copy(alpha = 0.22f)
                            else Color.Transparent
                        )
                        .border(
                            width = 1.dp,
                            color = if (selected) palette.accent.copy(alpha = 0.60f) else Color.Transparent,
                            shape = RoundedCornerShape(13.dp)
                        )
                        .clickable { onSelect(section) }
                        .padding(horizontal = 12.dp)
                        .testTag("connectivity_nav_${section.routeKey}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = stringResource(labelRes),
                        tint = if (selected) palette.accent else palette.iconSubtle,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = stringResource(labelRes),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (selected) palette.textPrimary else palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ConnectivityCompactTabs(
    activeSection: ConnectivitySection,
    onSelect: (ConnectivitySection) -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val items = listOf(
        Triple(ConnectivitySection.DASHBOARD, R.string.connectivity_tab_overview, Icons.Rounded.Dashboard),
        Triple(ConnectivitySection.BLUETOOTH, R.string.connectivity_tab_bluetooth, Icons.Rounded.Bluetooth),
        Triple(ConnectivitySection.PHONE, R.string.connectivity_tab_phone, Icons.Rounded.Call),
        Triple(ConnectivitySection.CONTACTS, R.string.connectivity_tab_contacts, Icons.Rounded.Contacts),
        Triple(ConnectivitySection.RECENT_CALLS, R.string.connectivity_tab_recents, Icons.Rounded.History)
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("connectivity_compact_tabs"),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items.forEach { (section, labelRes, icon) ->
            val selected = activeSection == section
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (selected) palette.accent.copy(alpha = 0.22f) else palette.panelElevated)
                    .border(
                        1.dp,
                        if (selected) palette.accent.copy(alpha = 0.65f) else palette.borderSubtle,
                        RoundedCornerShape(12.dp)
                    )
                    .clickable { onSelect(section) }
                    .testTag("connectivity_nav_${section.routeKey}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = stringResource(labelRes),
                    tint = if (selected) palette.accent else palette.iconSubtle,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

/**
 * Connectivity Dashboard featuring the four primary automotive shortcuts:
 * 1. Bluetooth, 2. Phone, 3. Contacts, 4. Recent Calls
 * paired with the live Bluetooth A2DP Music Player card.
 */
@Composable
private fun ConnectivityDashboardView(
    btState: BluetoothConnectivityState,
    mediaState: MediaUiState,
    contactsState: ContactsUiState,
    recentCallsState: RecentCallsUiState,
    isWideLayout: Boolean,
    onSelectSection: (ConnectivitySection) -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaPrevious: () -> Unit,
    onMediaNext: () -> Unit,
    onConfigureMediaAccess: () -> Unit
) {
    val bluetoothSub = btState.connectedDevice?.displayName
        ?: if (btState.isEnabled) stringResource(R.string.connectivity_shortcut_bluetooth_sub)
        else stringResource(R.string.connectivity_status_bt_off)

    val phoneSub = if (btState.isHfpActive) {
        stringResource(R.string.connectivity_dialer_hfp_ready)
    } else {
        stringResource(R.string.connectivity_shortcut_phone_sub)
    }

    val contactsSub = if (contactsState.hasPermission) {
        "${contactsState.contacts.size} contacts"
    } else {
        stringResource(R.string.connectivity_shortcut_contacts_sub)
    }

    val recentsSub = if (recentCallsState.hasPermission) {
        "${recentCallsState.entries.size} recent"
    } else {
        stringResource(R.string.connectivity_shortcut_recents_sub)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("connectivity_dashboard_pane"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 4 Prominent Connectivity Dashboard Shortcuts in exact required order:
        // Bluetooth | Phone | Contacts | Recent Calls
        Row(
            modifier = Modifier
                .weight(if (isWideLayout) 0.56f else 0.52f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ConnectivityShortcutCard(
                title = stringResource(R.string.connectivity_tab_bluetooth),
                subtitle = bluetoothSub,
                icon = if (btState.connectedDevice != null) Icons.Rounded.BluetoothConnected else Icons.Rounded.Bluetooth,
                isHighlighted = btState.connectedDevice != null,
                testTag = "connectivity_shortcut_bluetooth",
                onClick = { onSelectSection(ConnectivitySection.BLUETOOTH) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )

            ConnectivityShortcutCard(
                title = stringResource(R.string.connectivity_tab_phone),
                subtitle = phoneSub,
                icon = Icons.Rounded.Call,
                isHighlighted = btState.isHfpActive,
                testTag = "connectivity_shortcut_phone",
                onClick = { onSelectSection(ConnectivitySection.PHONE) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )

            ConnectivityShortcutCard(
                title = stringResource(R.string.connectivity_tab_contacts),
                subtitle = contactsSub,
                icon = Icons.Rounded.Contacts,
                isHighlighted = false,
                testTag = "connectivity_shortcut_contacts",
                onClick = { onSelectSection(ConnectivitySection.CONTACTS) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )

            ConnectivityShortcutCard(
                title = stringResource(R.string.connectivity_tab_recents),
                subtitle = recentsSub,
                icon = Icons.Rounded.History,
                isHighlighted = false,
                testTag = "connectivity_shortcut_recent_calls",
                onClick = { onSelectSection(ConnectivitySection.RECENT_CALLS) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }

        // Integrated Live Bluetooth A2DP Music Player Card
        BluetoothA2dpMusicCard(
            btState = btState,
            mediaState = mediaState,
            onPlayPause = onMediaPlayPause,
            onPrevious = onMediaPrevious,
            onNext = onMediaNext,
            onConfigureMediaAccess = onConfigureMediaAccess,
            modifier = Modifier
                .weight(if (isWideLayout) 0.44f else 0.48f)
                .fillMaxWidth()
        )
    }
}

@Composable
private fun ConnectivityShortcutCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    isHighlighted: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current

    OemPanelCard(
        modifier = modifier.testTag(testTag),
        cornerRadius = 18.dp,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                OemHomeTileEmblem(
                    icon = icon,
                    contentDescription = title,
                    size = 74.dp,
                    isHighlighted = isHighlighted
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 17.sp
                    ),
                    color = palette.textPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 2
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isHighlighted) Color(0xFF4CD97B) else palette.textSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
