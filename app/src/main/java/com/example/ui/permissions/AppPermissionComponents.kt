package com.example.ui.permissions

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.permissions.AppPermissionCentreUiState
import com.example.permissions.AppPermissionClassifier
import com.example.permissions.AutoDeckPermissionItem
import com.example.permissions.InstalledAppPermissionInfo
import com.example.permissions.PermissionCategory
import com.example.permissions.PermissionGrantStatus
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme

@Composable
internal fun PermissionStatusSummaryCard(
    uiState: AppPermissionCentreUiState,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val total = uiState.autoDeckPermissions.size.coerceAtLeast(1)
    val healthy = uiState.totalGrantedCount
    val progress = (healthy.toFloat() / total.toFloat()).coerceIn(0f, 1f)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.panelElevated,
        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.35f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("permission_summary_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.permission_centre_status_overview),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    Text(
                        text = "$healthy of ${uiState.autoDeckPermissions.size} permissions healthy or not required",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SummaryStatPill(
                        label = "Core",
                        value = "${uiState.grantedCoreCount}/${uiState.totalCoreCount}",
                        tint = if (uiState.missingRequiredCount == 0) palette.accent else palette.warningAmber
                    )
                    SummaryStatPill(
                        label = "Missing",
                        value = "${uiState.missingRequiredCount + uiState.missingOptionalCount}",
                        tint = if (uiState.missingRequiredCount > 0) palette.warningAmber else palette.textSecondary
                    )
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                color = if (uiState.missingRequiredCount > 0) palette.warningAmber else palette.accent,
                trackColor = palette.sliderInactive,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
            )
        }
    }
}

@Composable
private fun SummaryStatPill(
    label: String,
    value: String,
    tint: Color
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = palette.panelMid,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = tint
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
        }
    }
}

@Composable
internal fun AutoDeckPermissionCard(
    item: AutoDeckPermissionItem,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    var expanded by remember(item.id) { mutableStateOf(!item.status.isHealthy) }
    val statusColor = permissionStatusColor(item.status)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.panelMid,
        border = BorderStroke(
            width = 1.dp,
            color = if (item.status.isHealthy) palette.borderSubtle else palette.warningAmber.copy(alpha = 0.55f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("permission_card_${item.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = statusColor.copy(alpha = 0.16f),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = categoryGlyph(item.category),
                            contentDescription = item.category.label,
                            tint = statusColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (item.isRequiredForCore) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = palette.accentContainer
                            ) {
                                Text(
                                    text = "Core",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.accent,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = item.featureLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                PermissionStatusBadge(status = item.status)
            }

            Text(
                text = item.whyNeeded,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textPrimary
            )

            AnimatedVisibility(visible = expanded) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.backgroundTop.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.permission_centre_troubleshooting_title),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.accent
                        )
                        Text(
                            text = item.troubleshootingSteps,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                        Text(
                            text = "Permission: ${item.manifestPermission}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary.copy(alpha = 0.8f)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = { playUiClick(); expanded = !expanded },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("permission_troubleshoot_${item.id}")
                ) {
                    Text(
                        text = if (expanded) "Hide Steps" else "Troubleshooting",
                        color = palette.textSecondary
                    )
                }

                OutlinedButton(
                    onClick = { playUiClick(); onOpenSettings() },
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("permission_open_settings_${item.id}")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.externalOpen(),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.permission_centre_open_settings),
                        color = palette.accent,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
internal fun InstalledAppListRow(
    app: InstalledAppPermissionInfo,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) palette.accentContainer else palette.panelElevated,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) palette.accent else palette.borderSubtle
        ),
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("permission_app_row_${app.packageName}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AppIconAvatar(icon = app.icon, label = app.label)
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = app.label,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (app.isAutoDeck) {
                        Surface(shape = RoundedCornerShape(5.dp), color = palette.accent.copy(alpha = 0.2f)) {
                            Text(
                                text = "This App",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accent,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                val meta = when {
                    !app.permissionsExposed -> "Permissions not exposed"
                    app.requestedPermissionsCount == 0 -> "No tracked permissions declared"
                    else -> "${app.grantedPermissionsCount}/${app.requestedPermissionsCount} granted"
                }
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = AutoDeckKiaNavGlyphs.chevronRight(),
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
internal fun InstalledAppDetailPanel(
    app: InstalledAppPermissionInfo,
    onOpenAppSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("permission_app_detail_panel"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AppIconAvatar(icon = app.icon, label = app.label, sizeDp = 48)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("permission_app_detail_title")
                )
                Text(
                    text = buildString {
                        append(app.packageName)
                        if (app.versionName.isNotBlank()) append(" • v${app.versionName}")
                        if (app.isSystemApp) append(" • System")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Button(
            onClick = { playUiClick(); onOpenAppSettings() },
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.accent,
                contentColor = palette.onAccent
            ),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("permission_open_app_info_button")
        ) {
            Icon(
                imageVector = AutoDeckKiaNavGlyphs.settings(filled = true),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.permission_centre_open_app_info), maxLines = 1)
        }

        if (!app.permissionsExposed) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.panelElevated,
                border = BorderStroke(1.dp, palette.warningAmber.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.permission_centre_unexposed_notice),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    modifier = Modifier.padding(12.dp)
                )
            }
        } else if (app.categorySummaries.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = palette.panelElevated,
                border = BorderStroke(1.dp, palette.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.permission_centre_no_tracked_perms),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    modifier = Modifier.padding(12.dp)
                )
            }
        } else {
            app.categorySummaries.forEach { group ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = palette.panelElevated,
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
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
                                    imageVector = categoryGlyph(group.category),
                                    contentDescription = group.category.label,
                                    tint = palette.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = group.category.label,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary
                                )
                            }
                            Text(
                                text = group.statusLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (group.grantedCount == group.totalCount) palette.accent else palette.warningAmber
                            )
                        }
                        Text(
                            text = group.permissions.joinToString(", ") {
                                AppPermissionClassifier.readablePermissionName(it)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionStatusBadge(status: PermissionGrantStatus) {
    val color = permissionStatusColor(status)
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Text(
                text = status.label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = color,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun AppIconAvatar(
    icon: Drawable?,
    label: String,
    sizeDp: Int = 38
) {
    val palette = LocalAutoDeckTheme.current
    val bitmap = remember(icon) {
        icon?.let { drawable ->
            runCatching {
                val w = drawable.intrinsicWidth.coerceIn(1, 128)
                val h = drawable.intrinsicHeight.coerceIn(1, 128)
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                drawable.setBounds(0, 0, canvas.width, canvas.height)
                drawable.draw(canvas)
                bmp
            }.getOrNull()
        }
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = label,
            modifier = Modifier
                .size(sizeDp.dp)
                .clip(RoundedCornerShape(10.dp))
        )
    } else {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = palette.panelMid,
            modifier = Modifier.size(sizeDp.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.gridApps(filled = true),
                    contentDescription = label,
                    tint = palette.accent,
                    modifier = Modifier.size((sizeDp / 2).dp)
                )
            }
        }
    }
}

@Composable
private fun permissionStatusColor(status: PermissionGrantStatus): Color {
    val palette = LocalAutoDeckTheme.current
    return when {
        status == PermissionGrantStatus.GRANTED -> palette.accent
        status.isHealthy -> palette.textSecondary
        else -> palette.warningAmber
    }
}

private fun categoryGlyph(category: PermissionCategory) = when (category) {
    PermissionCategory.LOCATION -> AutoDeckKiaNavGlyphs.locationPin(filled = true)
    PermissionCategory.MICROPHONE -> AutoDeckKiaVehicleMediaGlyphs.mic(filled = true)
    PermissionCategory.PHONE -> AutoDeckKiaVehicleMediaGlyphs.phone(filled = true)
    PermissionCategory.STORAGE -> AutoDeckKiaVehicleMediaGlyphs.storage()
    PermissionCategory.BLUETOOTH -> AutoDeckKiaVehicleMediaGlyphs.bluetooth(connected = true)
    PermissionCategory.CAMERA -> AutoDeckKiaNavGlyphs.camera(filled = true)
    PermissionCategory.CALENDAR -> AutoDeckKiaNavGlyphs.calendar(filled = true)
    PermissionCategory.NOTIFICATIONS -> AutoDeckKiaVehicleMediaGlyphs.bell()
    PermissionCategory.SPECIAL -> AutoDeckKiaNavGlyphs.shield(filled = true)
    PermissionCategory.ALL, PermissionCategory.OTHER -> AutoDeckKiaNavGlyphs.shield()
}
