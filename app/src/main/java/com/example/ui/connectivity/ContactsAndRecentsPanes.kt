package com.example.ui.connectivity

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallMissed
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.connectivity.CallDirection
import com.example.connectivity.ContactsCallLogRepository
import com.example.connectivity.ContactsUiState
import com.example.connectivity.PhoneContact
import com.example.connectivity.RecentCallEntry
import com.example.connectivity.RecentCallsUiState
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemPanelCard
import com.example.ui.theme.LocalAutoDeckTheme

/**
 * Permission-gated automotive Contacts pane with instant search, Favorites filter,
 * and one-tap hands-free calling. Never displays contacts without READ_CONTACTS permission.
 */
@Composable
fun ContactsPane(
    state: ContactsUiState,
    onSearchQueryChange: (String) -> Unit,
    onFavoritesOnlyChange: (Boolean) -> Unit,
    onRequestContactsPermission: () -> Unit,
    onRefreshContacts: () -> Unit,
    onCallContact: (PhoneContact) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    OemPanelCard(
        modifier = modifier
            .fillMaxSize()
            .testTag("connectivity_contacts_pane"),
        cornerRadius = 18.dp
    ) {
        if (!state.hasPermission) {
            PermissionPromptBox(
                icon = Icons.Rounded.Contacts,
                title = stringResource(R.string.connectivity_contacts_perm_title),
                description = stringResource(R.string.connectivity_contacts_perm_desc),
                buttonLabel = stringResource(R.string.connectivity_contacts_grant),
                buttonTag = "contacts_grant_permission_button",
                onGrantClick = onRequestContactsPermission
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = stringResource(R.string.connectivity_contacts_search_hint),
                                color = palette.textSecondary
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.textSecondary)
                        },
                        trailingIcon = {
                            if (state.searchQuery.isNotEmpty()) {
                                IconButton(onClick = {
                                    playUiClick()
                                    onSearchQueryChange("")
                                }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.cd_clear_search),
                                        tint = palette.textSecondary
                                    )
                                }
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary,
                            focusedBorderColor = palette.accent,
                            unfocusedBorderColor = palette.borderSubtle,
                            focusedContainerColor = palette.panelElevated,
                            unfocusedContainerColor = palette.panelElevated
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("contacts_search_input")
                    )

                    FilterChip(
                        selected = !state.favoritesOnly,
                        onClick = {
                            playUiClick()
                            onFavoritesOnlyChange(false)
                        },
                        label = { Text(stringResource(R.string.connectivity_contacts_all)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accent,
                            selectedLabelColor = Color.White,
                            containerColor = palette.panelElevated,
                            labelColor = palette.textPrimary
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("contacts_filter_all")
                    )

                    FilterChip(
                        selected = state.favoritesOnly,
                        onClick = {
                            playUiClick()
                            onFavoritesOnlyChange(true)
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = if (state.favoritesOnly) Color.White else Color(0xFFFFCA28),
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(stringResource(R.string.connectivity_contacts_favorites)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accent,
                            selectedLabelColor = Color.White,
                            containerColor = palette.panelElevated,
                            labelColor = palette.textPrimary
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("contacts_filter_favorites")
                    )

                    IconButton(
                        onClick = {
                            playUiClick()
                            onRefreshContacts()
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh Contacts",
                            tint = palette.iconPrimary
                        )
                    }
                }

                if (state.isLoading) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = palette.accent)
                    }
                } else {
                    val displayed = state.filteredContacts
                    if (displayed.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = stringResource(R.string.connectivity_contacts_empty),
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textSecondary
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 8.dp)
                        ) {
                            items(displayed, key = { it.id }) { contact ->
                                ContactListRow(
                                    contact = contact,
                                    onCall = { onCallContact(contact) }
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
private fun ContactListRow(
    contact: PhoneContact,
    onCall: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.panelElevated.copy(alpha = 0.72f))
            .border(1.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("contact_row_${contact.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(palette.accent.copy(alpha = 0.22f))
                .border(1.dp, palette.accent.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = contact.displayName.take(1).uppercase(),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.accent
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = contact.displayName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (contact.isFavorite) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = Color(0xFFFFCA28),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            val sub = if (contact.phoneTypeLabel.isNotBlank()) {
                "${contact.phoneNumber} • ${contact.phoneTypeLabel}"
            } else {
                contact.phoneNumber
            }
            Text(
                text = sub,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Button(
            onClick = {
                playUiClick()
                onCall()
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF1DB954),
                contentColor = Color.White
            ),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("contact_call_${contact.id}")
        ) {
            Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.connectivity_dialer_call))
        }
    }
}

/**
 * Permission-gated automotive Recent Calls pane showing caller name, number, call direction,
 * timestamp, duration, and one-tap redial.
 */
@Composable
fun RecentCallsPane(
    state: RecentCallsUiState,
    onMissedOnlyChange: (Boolean) -> Unit,
    onRequestCallLogPermission: () -> Unit,
    onRefreshRecents: () -> Unit,
    onCallEntry: (RecentCallEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    OemPanelCard(
        modifier = modifier
            .fillMaxSize()
            .testTag("connectivity_recents_pane"),
        cornerRadius = 18.dp
    ) {
        if (!state.hasPermission) {
            PermissionPromptBox(
                icon = Icons.Rounded.History,
                title = stringResource(R.string.connectivity_recents_perm_title),
                description = stringResource(R.string.connectivity_recents_perm_desc),
                buttonLabel = stringResource(R.string.connectivity_recents_grant),
                buttonTag = "recents_grant_permission_button",
                onGrantClick = onRequestCallLogPermission
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !state.missedOnly,
                            onClick = {
                                playUiClick()
                                onMissedOnlyChange(false)
                            },
                            label = { Text(stringResource(R.string.connectivity_recents_all)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accent,
                                selectedLabelColor = Color.White,
                                containerColor = palette.panelElevated,
                                labelColor = palette.textPrimary
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("recents_filter_all")
                        )
                        FilterChip(
                            selected = state.missedOnly,
                            onClick = {
                                playUiClick()
                                onMissedOnlyChange(true)
                            },
                            label = { Text(stringResource(R.string.connectivity_recents_missed)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFFD93848),
                                selectedLabelColor = Color.White,
                                containerColor = palette.panelElevated,
                                labelColor = palette.textPrimary
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("recents_filter_missed")
                        )
                    }

                    IconButton(
                        onClick = {
                            playUiClick()
                            onRefreshRecents()
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh Call History",
                            tint = palette.iconPrimary
                        )
                    }
                }

                if (state.isLoading) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = palette.accent)
                    }
                } else {
                    val displayed = state.filteredEntries
                    if (displayed.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = stringResource(R.string.connectivity_recents_empty),
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textSecondary
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 8.dp)
                        ) {
                            items(displayed, key = { it.id }) { entry ->
                                RecentCallRow(
                                    entry = entry,
                                    onCall = { onCallEntry(entry) }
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
private fun RecentCallRow(
    entry: RecentCallEntry,
    onCall: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    val (dirIcon, dirColor, dirLabel) = when (entry.direction) {
        CallDirection.INCOMING -> Triple(Icons.AutoMirrored.Rounded.CallReceived, Color(0xFF4CD97B), "Incoming")
        CallDirection.OUTGOING -> Triple(Icons.AutoMirrored.Rounded.CallMade, Color(0xFF56CCF2), "Outgoing")
        CallDirection.MISSED -> Triple(Icons.AutoMirrored.Rounded.CallMissed, Color(0xFFFF5C6C), "Missed")
        CallDirection.REJECTED -> Triple(Icons.Rounded.Block, Color(0xFFFFB74D), "Declined")
        CallDirection.UNKNOWN -> Triple(Icons.Rounded.Call, palette.textSecondary, "Call")
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.panelElevated.copy(alpha = 0.72f))
            .border(1.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("recent_call_row_${entry.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(dirColor.copy(alpha = 0.16f))
                .border(1.dp, dirColor.copy(alpha = 0.40f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = dirIcon,
                contentDescription = dirLabel,
                tint = dirColor,
                modifier = Modifier.size(22.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.displayTitle,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (entry.direction == CallDirection.MISSED) Color(0xFFFF6B7A) else palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val metaParts = buildList {
                if (entry.callerName.isNotBlank() && entry.phoneNumber.isNotBlank()) {
                    add(entry.phoneNumber)
                }
                add(dirLabel)
                val ts = ContactsCallLogRepository.formatCallTimestamp(entry.timestampMs)
                if (ts.isNotBlank()) add(ts)
                if (entry.durationSeconds > 0L) {
                    add(ContactsCallLogRepository.formatCallDuration(entry.durationSeconds))
                }
            }
            Text(
                text = metaParts.joinToString(" • "),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Button(
            onClick = {
                playUiClick()
                onCall()
            },
            enabled = entry.phoneNumber.isNotBlank(),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF1DB954),
                contentColor = Color.White
            ),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("recent_call_dial_${entry.id}")
        ) {
            Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.connectivity_dialer_call))
        }
    }
}

@Composable
private fun PermissionPromptBox(
    icon: ImageVector,
    title: String,
    description: String,
    buttonLabel: String,
    buttonTag: String,
    onGrantClick: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(palette.accent.copy(alpha = 0.16f))
                .border(BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f)), RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(32.dp)
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
            color = palette.textPrimary
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary
        )
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = {
                playUiClick()
                onGrantClick()
            },
            colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White),
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag(buttonTag)
        ) {
            Text(buttonLabel, style = MaterialTheme.typography.titleSmall)
        }
    }
}
