package com.example.ui.profiles

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.profiles.DriverProfile
import com.example.profiles.DriverProfileAccent
import com.example.profiles.DriverProfileIcon
import com.example.profiles.DriverProfileSnapshot
import com.example.profiles.DriverProfilesStoreState
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground

@Composable
fun DriverProfileStudioScreen(
    storeState: DriverProfilesStoreState,
    onCreateProfile: (name: String, icon: DriverProfileIcon, accent: DriverProfileAccent, copyCurrentSetup: Boolean) -> Unit,
    onUpdateProfileMeta: (profileId: String, name: String, icon: DriverProfileIcon, accent: DriverProfileAccent) -> Unit,
    onUpdateProfileSnapshot: (profileId: String, snapshot: DriverProfileSnapshot) -> Unit,
    onSaveCurrentSetupToProfile: (profileId: String) -> Unit,
    onSwitchProfile: (profileId: String) -> Unit,
    onDeleteProfile: (profileId: String) -> Unit,
    onToggleAutoSaveOnSwitch: (Boolean) -> Unit,
    onOpenBackupCentre: () -> Unit,
    onOpenDashboardStudio: () -> Unit = {},
    onOpenWallpaperStudio: () -> Unit = {},
    onOpenSoundStudio: () -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    val safeState = remember(storeState) { storeState.sanitized() }
    val activeProfile = safeState.activeProfile()
    var selectedProfileId by remember(safeState.profiles) {
        mutableStateOf(
            if (safeState.profiles.any { it.id == activeProfile.id }) activeProfile.id else safeState.profiles.first().id
        )
    }
    val selectedProfile = safeState.profiles.firstOrNull { it.id == selectedProfileId } ?: activeProfile

    var showCreateDialog by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<DriverProfile?>(null) }
    var deletingProfile by remember { mutableStateOf<DriverProfile?>(null) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    val canCreateMore = safeState.profiles.size < DriverProfilesStoreState.MAX_PROFILES

    BackHandler { onBack() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.backgroundTop, palette.backgroundBottom)
                )
            )
            .testTag("driver_profile_studio_screen")
    ) {
        ThemeDecorativeBackground(palette = palette)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                .navigationBarsPadding()
        ) {
            DriverProfileHeaderBar(
                activeProfileName = activeProfile.name,
                profileCount = safeState.profiles.size,
                maxProfiles = DriverProfilesStoreState.MAX_PROFILES,
                canCreateMore = canCreateMore,
                onCreateClick = {
                    playUiClick()
                    showCreateDialog = true
                },
                onBack = {
                    playUiClick()
                    onBack()
                }
            )
            OemHorizontalAccentDivider()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DriverProfileHonestyBanner()

                AnimatedVisibility(
                    visible = !statusBanner.isNullOrBlank(),
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    statusBanner?.let { msg ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = palette.accentContainer,
                            border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("driver_profile_status_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaNavGlyphs.checkCircle(filled = true),
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { statusBanner = null },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = AutoDeckKiaNavGlyphs.close(),
                                        contentDescription = "Dismiss status",
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                if (maxWidth >= 780.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        LazyColumn(
                            modifier = Modifier
                                .weight(0.42f)
                                .fillMaxHeight(),
                            contentPadding = PaddingValues(bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(items = safeState.profiles, key = { it.id }) { profile ->
                                DriverProfileListCard(
                                    profile = profile,
                                    isActive = profile.id == safeState.activeProfileId,
                                    isSelected = profile.id == selectedProfile.id,
                                    onSelect = {
                                        playUiClick()
                                        selectedProfileId = profile.id
                                    },
                                    onSwitchTo = {
                                        playUiClick()
                                        selectedProfileId = profile.id
                                        onSwitchProfile(profile.id)
                                        statusBanner = "Switched cockpit to ${profile.name}"
                                    },
                                    onEdit = {
                                        playUiClick()
                                        editingProfile = profile
                                    },
                                    onDelete = {
                                        playUiClick()
                                        deletingProfile = profile
                                    }
                                )
                            }
                        }

                        DriverProfileInspectorPane(
                            profile = selectedProfile,
                            isActive = selectedProfile.id == safeState.activeProfileId,
                            autoSaveOnSwitch = safeState.autoSaveOnSwitch,
                            onToggleAutoSave = {
                                playUiClick()
                                onToggleAutoSaveOnSwitch(it)
                            },
                            onSnapshotChange = { updated ->
                                onUpdateProfileSnapshot(selectedProfile.id, updated)
                            },
                            onSaveCurrentSetupHere = {
                                playUiClick()
                                onSaveCurrentSetupToProfile(selectedProfile.id)
                                statusBanner = "Saved current cockpit setup into ${selectedProfile.name}"
                            },
                            onSwitchToProfile = {
                                playUiClick()
                                onSwitchProfile(selectedProfile.id)
                                statusBanner = "Switched cockpit to ${selectedProfile.name}"
                            },
                            onOpenBackupCentre = {
                                playUiClick()
                                onOpenBackupCentre()
                            },
                            onOpenDashboardStudio = {
                                playUiClick()
                                onOpenDashboardStudio()
                            },
                            onOpenWallpaperStudio = {
                                playUiClick()
                                onOpenWallpaperStudio()
                            },
                            onOpenSoundStudio = {
                                playUiClick()
                                onOpenSoundStudio()
                            },
                            modifier = Modifier
                                .weight(0.58f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                                .padding(bottom = 16.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(items = safeState.profiles, key = { it.id }) { profile ->
                            DriverProfileListCard(
                                profile = profile,
                                isActive = profile.id == safeState.activeProfileId,
                                isSelected = profile.id == selectedProfile.id,
                                onSelect = {
                                    playUiClick()
                                    selectedProfileId = profile.id
                                },
                                onSwitchTo = {
                                    playUiClick()
                                    selectedProfileId = profile.id
                                    onSwitchProfile(profile.id)
                                    statusBanner = "Switched cockpit to ${profile.name}"
                                },
                                onEdit = {
                                    playUiClick()
                                    editingProfile = profile
                                },
                                onDelete = {
                                    playUiClick()
                                    deletingProfile = profile
                                }
                            )
                        }
                        item(key = "inspector") {
                            DriverProfileInspectorPane(
                                profile = selectedProfile,
                                isActive = selectedProfile.id == safeState.activeProfileId,
                                autoSaveOnSwitch = safeState.autoSaveOnSwitch,
                                onToggleAutoSave = {
                                    playUiClick()
                                    onToggleAutoSaveOnSwitch(it)
                                },
                                onSnapshotChange = { updated ->
                                    onUpdateProfileSnapshot(selectedProfile.id, updated)
                                },
                                onSaveCurrentSetupHere = {
                                    playUiClick()
                                    onSaveCurrentSetupToProfile(selectedProfile.id)
                                    statusBanner = "Saved current cockpit setup into ${selectedProfile.name}"
                                },
                                onSwitchToProfile = {
                                    playUiClick()
                                    onSwitchProfile(selectedProfile.id)
                                    statusBanner = "Switched cockpit to ${selectedProfile.name}"
                                },
                                onOpenBackupCentre = {
                                    playUiClick()
                                    onOpenBackupCentre()
                                },
                                onOpenDashboardStudio = {
                                    playUiClick()
                                    onOpenDashboardStudio()
                                },
                                onOpenWallpaperStudio = {
                                    playUiClick()
                                    onOpenWallpaperStudio()
                                },
                                onOpenSoundStudio = {
                                    playUiClick()
                                    onOpenSoundStudio()
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateOrEditDriverProfileDialog(
            editingProfile = null,
            onConfirm = { name, icon, accent, copyCurrent ->
                playUiClick()
                onCreateProfile(name, icon, accent, copyCurrent)
                showCreateDialog = false
                statusBanner = "Created driver profile \"$name\""
            },
            onDismiss = { showCreateDialog = false }
        )
    }

    val editTarget = editingProfile
    if (editTarget != null) {
        CreateOrEditDriverProfileDialog(
            editingProfile = editTarget,
            onConfirm = { name, icon, accent, _ ->
                playUiClick()
                onUpdateProfileMeta(editTarget.id, name, icon, accent)
                editingProfile = null
                statusBanner = "Updated profile \"$name\""
            },
            onDismiss = { editingProfile = null }
        )
    }

    val deleteTarget = deletingProfile
    if (deleteTarget != null) {
        DeleteDriverProfileConfirmDialog(
            profile = deleteTarget,
            isActive = deleteTarget.id == safeState.activeProfileId,
            onConfirm = {
                playUiClick()
                onDeleteProfile(deleteTarget.id)
                if (selectedProfileId == deleteTarget.id) {
                    selectedProfileId = safeState.defaultProfileOrNull()?.id ?: safeState.profiles.first().id
                }
                deletingProfile = null
                statusBanner = "Deleted profile \"${deleteTarget.name}\""
            },
            onDismiss = { deletingProfile = null }
        )
    }
}

@Composable
private fun DriverProfileHeaderBar(
    activeProfileName: String,
    profileCount: Int,
    maxProfiles: Int,
    canCreateMore: Boolean,
    onCreateClick: () -> Unit,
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
                .testTag("driver_profile_back_button")
        ) {
            Icon(
                imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                contentDescription = stringResource(R.string.driver_profile_back_cd),
                tint = palette.textPrimary
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.driver_profile_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(
                    R.string.driver_profile_subtitle_fmt,
                    activeProfileName,
                    profileCount,
                    maxProfiles
                ),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Button(
            onClick = onCreateClick,
            enabled = canCreateMore,
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.accent,
                contentColor = palette.onAccent
            ),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("driver_profile_add_button")
        ) {
            Icon(
                imageVector = AutoDeckKiaNavGlyphs.add(),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.driver_profile_new_cta))
        }
    }
}
