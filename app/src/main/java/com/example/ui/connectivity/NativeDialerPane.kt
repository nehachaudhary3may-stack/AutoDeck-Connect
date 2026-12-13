package com.example.ui.connectivity

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.connectivity.ActiveCallState
import com.example.connectivity.BluetoothConnectivityState
import com.example.connectivity.ContactsCallLogRepository
import com.example.connectivity.ContactsUiState
import com.example.connectivity.PhoneContact
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemPanelCard
import com.example.ui.theme.LocalAutoDeckTheme

private data class DialKeySpec(
    val primary: String,
    val secondary: String = "",
    val longPressChar: String? = null
)

private val DIAL_KEYPAD_ROWS = listOf(
    listOf(DialKeySpec("1", ""), DialKeySpec("2", "ABC"), DialKeySpec("3", "DEF")),
    listOf(DialKeySpec("4", "GHI"), DialKeySpec("5", "JKL"), DialKeySpec("6", "MNO")),
    listOf(DialKeySpec("7", "PQRS"), DialKeySpec("8", "TUV"), DialKeySpec("9", "WXYZ")),
    listOf(DialKeySpec("*", ""), DialKeySpec("0", "+", longPressChar = "+"), DialKeySpec("#", ""))
)

/**
 * Large-target automotive touchscreen Native Phone Dialer with Bluetooth HFP awareness,
 * instant contact matching, and quick-dial favorites.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NativeDialerPane(
    btState: BluetoothConnectivityState,
    contactsState: ContactsUiState,
    activeCallState: ActiveCallState,
    hasPhonePermission: Boolean,
    isWideLayout: Boolean,
    onPlaceCall: (number: String, displayName: String?) -> Unit,
    onRequestPhonePermissions: () -> Unit,
    onReturnToActiveCall: () -> Unit,
    onOpenBluetoothTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    var dialedNumber by rememberSaveable { mutableStateOf("") }

    val matchingContacts = remember(dialedNumber, contactsState.contacts, contactsState.hasPermission) {
        val digits = dialedNumber.filter { it.isDigit() }
        if (!contactsState.hasPermission || digits.length < 2) {
            emptyList()
        } else {
            contactsState.contacts.filter { it.normalizedNumber.contains(digits) }.take(4)
        }
    }

    val keypadContent: @Composable (Modifier) -> Unit = { colModifier ->
        OemPanelCard(
            modifier = colModifier.testTag("native_dialer_keypad_card"),
            cornerRadius = 18.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Number display + Backspace
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.panelElevated)
                        .border(1.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = dialedNumber.ifEmpty { stringResource(R.string.connectivity_dialer_placeholder) },
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = if (dialedNumber.length > 12) 20.sp else 24.sp
                        ),
                        color = if (dialedNumber.isEmpty()) palette.textSecondary else palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dialer_number_display")
                    )

                    if (dialedNumber.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .combinedClickable(
                                    onClick = {
                                        playUiClick()
                                        dialedNumber = dialedNumber.dropLast(1)
                                    },
                                    onLongClick = {
                                        playUiClick()
                                        dialedNumber = ""
                                    }
                                )
                                .testTag("dialer_backspace_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                contentDescription = stringResource(R.string.connectivity_dialer_backspace),
                                tint = palette.iconPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                // Matching contact quick-pick chips
                if (matchingContacts.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(matchingContacts, key = { it.id }) { contact ->
                            OutlinedButton(
                                onClick = {
                                    playUiClick()
                                    onPlaceCall(contact.phoneNumber, contact.displayName)
                                },
                                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.50f)),
                                shape = RoundedCornerShape(999.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "${contact.displayName} • ${contact.phoneNumber}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // 3x4 Large Automotive Keypad
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DIAL_KEYPAD_ROWS.forEach { rowKeys ->
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowKeys.forEach { key ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(palette.panelElevated.copy(alpha = 0.85f))
                                        .border(1.dp, palette.borderSubtle, RoundedCornerShape(14.dp))
                                        .combinedClickable(
                                            onClick = {
                                                playUiClick()
                                                if (dialedNumber.length < 24) {
                                                    dialedNumber += key.primary
                                                }
                                            },
                                            onLongClick = {
                                                key.longPressChar?.let { ch ->
                                                    playUiClick()
                                                    if (dialedNumber.length < 24) {
                                                        dialedNumber += ch
                                                    }
                                                }
                                            }
                                        )
                                        .testTag("dialer_key_${key.primary}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = key.primary,
                                            style = MaterialTheme.typography.headlineSmall.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = palette.textPrimary
                                        )
                                        if (key.secondary.isNotEmpty()) {
                                            Text(
                                                text = key.secondary,
                                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                                                color = palette.textSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Large Green Call Action Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (activeCallState.isInCall) {
                        Button(
                            onClick = {
                                playUiClick()
                                onReturnToActiveCall()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .testTag("dialer_return_active_call_button")
                        ) {
                            Icon(Icons.Rounded.PhoneInTalk, contentDescription = null, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "${stringResource(R.string.connectivity_call_return)} (${ContactsCallLogRepository.formatCallDuration(activeCallState.durationSeconds)})",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                    } else {
                        Button(
                            onClick = {
                                playUiClick()
                                onPlaceCall(dialedNumber, null)
                            },
                            enabled = dialedNumber.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF1DB954),
                                contentColor = Color.White,
                                disabledContainerColor = Color(0xFF1DB954).copy(alpha = 0.28f),
                                disabledContentColor = Color.White.copy(alpha = 0.55f)
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp)
                                .testTag("dialer_call_button")
                        ) {
                            Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(24.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.connectivity_dialer_call),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                }
            }
        }
    }

    val statusAndFavoritesContent: @Composable (Modifier) -> Unit = { colModifier ->
        Column(
            modifier = colModifier,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Hands-Free Connection & Permission Card
            OemPanelCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dialer_hfp_status_card"),
                cornerRadius = 18.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BluetoothConnected,
                            contentDescription = null,
                            tint = if (btState.connectedDevice != null) Color(0xFF4CD97B) else palette.textSecondary,
                            modifier = Modifier.size(24.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (btState.connectedDevice != null) {
                                    "${stringResource(R.string.connectivity_dialer_hfp_ready)} • ${btState.connectedDevice.displayName}"
                                } else {
                                    stringResource(R.string.connectivity_status_not_connected)
                                },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (btState.connectedDevice != null) {
                                    btState.capabilities.summaryLabel
                                } else {
                                    stringResource(R.string.connectivity_dialer_hfp_standby)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary,
                                maxLines = 2
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!hasPhonePermission) {
                            Button(
                                onClick = {
                                    playUiClick()
                                    onRequestPhonePermissions()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("dialer_request_phone_permission_button")
                            ) {
                                Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.connectivity_phone_perm_btn))
                            }
                        }

                        if (btState.connectedDevice == null) {
                            OutlinedButton(
                                onClick = {
                                    playUiClick()
                                    onOpenBluetoothTab()
                                },
                                border = BorderStroke(1.dp, palette.borderSubtle),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text(stringResource(R.string.connectivity_tab_bluetooth), color = palette.textPrimary)
                            }
                        }
                    }
                }
            }

            // Quick-Dial Favorites Card
            OemPanelCard(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("dialer_favorites_card"),
                cornerRadius = 18.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = Color(0xFFFFCA28),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.connectivity_dialer_favorites),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                    }
                    Spacer(Modifier.height(10.dp))

                    val favorites = contactsState.favoriteContacts
                    if (!contactsState.hasPermission || favorites.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.connectivity_dialer_no_favorites),
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(favorites, key = { "fav_${it.id}" }) { contact ->
                                QuickDialFavoriteRow(
                                    contact = contact,
                                    onCall = { onPlaceCall(contact.phoneNumber, contact.displayName) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (isWideLayout) {
        Row(
            modifier = modifier
                .fillMaxSize()
                .testTag("connectivity_phone_pane"),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            keypadContent(
                Modifier
                    .weight(0.52f)
                    .fillMaxHeight()
            )
            statusAndFavoritesContent(
                Modifier
                    .weight(0.48f)
                    .fillMaxHeight()
            )
        }
    } else {
        Column(
            modifier = modifier
                .fillMaxSize()
                .testTag("connectivity_phone_pane"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            keypadContent(
                Modifier
                    .weight(0.66f)
                    .fillMaxWidth()
            )
            statusAndFavoritesContent(
                Modifier
                    .weight(0.34f)
                    .fillMaxWidth()
            )
        }
    }
}

@Composable
private fun QuickDialFavoriteRow(
    contact: PhoneContact,
    onCall: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.panelElevated.copy(alpha = 0.72f))
            .border(1.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(palette.accent.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = contact.displayName.take(1).uppercase(),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.accent
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = contact.displayName,
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = contact.phoneNumber,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 1
            )
        }
        IconButton(
            onClick = {
                playUiClick()
                onCall()
            },
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(Color(0xFF1DB954).copy(alpha = 0.20f))
        ) {
            Icon(
                imageVector = Icons.Rounded.Call,
                contentDescription = stringResource(R.string.connectivity_dialer_call),
                tint = Color(0xFF4CD97B),
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
