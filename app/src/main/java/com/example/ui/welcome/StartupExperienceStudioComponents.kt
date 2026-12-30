package com.example.ui.welcome

import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.startup.StartupAnimationStyle
import com.example.startup.StartupBackgroundStyle
import com.example.startup.StartupExperienceConfig
import com.example.startup.StartupPreset
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import java.io.File

private val PreviewMidnight = Color(0xFF00001A)
private val PreviewObsidianTop = Color(0xFF141820)
private val PreviewObsidianBottom = Color(0xFF080A0F)
private val PreviewAuroraTop = Color(0xFF051933)
private val PreviewAuroraBottom = Color(0xFF030B18)
private val PreviewAmberTop = Color(0xFF28180C)
private val PreviewAmberBottom = Color(0xFF0E0908)
private val PreviewDaylightTop = Color(0xFFEEF3FA)
private val PreviewDaylightBottom = Color(0xFFD2DCEA)
private val PreviewDaylightInk = Color(0xFF102038)
private val PreviewPulseAccent = Color(0xFF3E8EFF)

@Composable
fun StartupStudioPreviewCard(
    config: StartupExperienceConfig,
    driverName: String,
    replayToken: Int,
    onReplayAnimation: () -> Unit,
    onPreviewFullStartup: () -> Unit,
    onPreviewVideoOnly: () -> Unit,
    showVideoPreviewButton: Boolean,
    modifier: Modifier = Modifier,
    previewBadgeLabel: String? = null
) {
    val palette = LocalAutoDeckTheme.current
    val effectiveDuration = config.effectiveAnimationDurationMs()
    val progress = remember(replayToken, config.animationStyle, config.effectivePlaybackMode) {
        Animatable(if (effectiveDuration == 0) 1f else 0f)
    }

    LaunchedEffect(replayToken, config.animationStyle, effectiveDuration) {
        if (effectiveDuration <= 0) {
            progress.snapTo(1f)
        } else {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = effectiveDuration,
                    easing = FastOutSlowInEasing
                )
            )
        }
    }

    val customBitmap = remember(config.backgroundStyle, config.customBackgroundPath) {
        if (
            config.backgroundStyle == StartupBackgroundStyle.CUSTOM_PHOTO &&
            config.customBackgroundPath.isNotBlank()
        ) {
            val file = File(config.customBackgroundPath)
            if (file.exists()) {
                runCatching { BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() }.getOrNull()
            } else {
                null
            }
        } else {
            null
        }
    }

    val bgBrush = when (config.backgroundStyle) {
        StartupBackgroundStyle.CRETA_MIDNIGHT ->
            Brush.verticalGradient(listOf(PreviewMidnight, PreviewMidnight))
        StartupBackgroundStyle.OBSIDIAN_STUDIO ->
            Brush.verticalGradient(listOf(PreviewObsidianTop, PreviewObsidianBottom))
        StartupBackgroundStyle.OCEAN_AURORA ->
            Brush.verticalGradient(listOf(PreviewAuroraTop, PreviewAuroraBottom))
        StartupBackgroundStyle.AMBER_HORIZON ->
            Brush.verticalGradient(listOf(PreviewAmberTop, PreviewAmberBottom))
        StartupBackgroundStyle.DAYLIGHT_TITANIUM ->
            Brush.verticalGradient(listOf(PreviewDaylightTop, PreviewDaylightBottom))
        StartupBackgroundStyle.CUSTOM_PHOTO ->
            Brush.verticalGradient(listOf(PreviewMidnight, PreviewObsidianBottom))
    }
    val useLightBackdropInk = config.backgroundStyle.isLightBackdrop && customBitmap == null
    val previewTitleColor = if (useLightBackdropInk) PreviewDaylightInk else Color.White
    val previewSubtitleColor = if (useLightBackdropInk) PreviewDaylightInk.copy(alpha = 0.80f) else Color.White.copy(alpha = 0.90f)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = palette.panelTop,
        border = BorderStroke(1.dp, palette.borderSubtle),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.startup_studio_preview_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary
                )
                Text(
                    text = previewBadgeLabel?.let { "$it • ${config.animationStyle.displayName}" }
                        ?: config.animationStyle.displayName,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            val p = progress.value
            val contentScale = when (config.animationStyle) {
                StartupAnimationStyle.ZOOM_HORIZON -> 0.92f + (0.08f * p)
                StartupAnimationStyle.PULSE_GLOW -> 0.97f + (0.03f * p)
                else -> 1f
            }
            val contentTranslationY = when (config.animationStyle) {
                StartupAnimationStyle.RISE_REVEAL -> (1f - p) * 26f
                else -> 0f
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(bgBrush)
                    .clickable(onClick = onReplayAnimation)
                    .testTag("startup_studio_live_preview")
            ) {
                if (customBitmap != null) {
                    Image(
                        bitmap = customBitmap,
                        contentDescription = stringResource(R.string.startup_studio_custom_bg_cd),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.45f))
                    )
                }

                if (config.animationStyle == StartupAnimationStyle.PULSE_GLOW) {
                    val glowAlpha = (0.28f * p).coerceIn(0f, 0.28f)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        PreviewPulseAccent.copy(alpha = glowAlpha),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = p
                            scaleX = contentScale
                            scaleY = contentScale
                            translationY = contentTranslationY
                        }
                ) {
                    if (config.showVehicleHero) {
                        Image(
                            painter = painterResource(id = R.drawable.welcome_creta_hero),
                            contentDescription = stringResource(R.string.cd_welcome_creta),
                            contentScale = ContentScale.Fit,
                            alignment = Alignment.BottomEnd,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .fillMaxWidth(0.52f)
                                .fillMaxHeight(0.62f)
                                .padding(end = 6.dp, bottom = 4.dp)
                        )
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ambient_hyundai_logo),
                            contentDescription = stringResource(R.string.cd_ambient_logo),
                            contentScale = ContentScale.Fit,
                            alignment = Alignment.CenterStart,
                            modifier = Modifier.height(22.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = config.resolvedHeadline(driverName),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = previewTitleColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("startup_studio_preview_headline")
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = config.resolvedSubtitle(),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = previewSubtitleColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("startup_studio_preview_subtitle")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onReplayAnimation,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.borderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.textPrimary),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("startup_studio_replay_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.refresh(),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.startup_studio_replay),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = onPreviewFullStartup,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1.3f)
                        .minimumInteractiveComponentSize()
                        .testTag("startup_studio_preview_full_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.play(filled = true),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.startup_studio_preview_full),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (showVideoPreviewButton) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onPreviewVideoOnly,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.accent),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("startup_studio_preview_video_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.play(filled = false),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.startup_studio_preview_video),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun StartupStudioPresetCard(
    preset: StartupPreset,
    selected: Boolean,
    onApply: () -> Unit,
    onDelete: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) palette.accentContainer.copy(alpha = 0.48f) else palette.panelElevated,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) palette.accent else palette.borderSubtle
        ),
        modifier = modifier
            .width(196.dp)
            .minimumInteractiveComponentSize()
            .clickable(onClick = onApply)
            .testTag("startup_preset_${preset.id}")
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (preset.isBuiltIn) {
                        stringResource(R.string.startup_studio_preset_builtin)
                    } else {
                        stringResource(R.string.startup_studio_preset_custom)
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (selected) palette.accent else palette.textSecondary
                )
                if (onDelete != null && !preset.isBuiltIn) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("startup_preset_delete_${preset.id}")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.delete(),
                            contentDescription = stringResource(R.string.startup_studio_delete_preset_cd),
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Text(
                text = preset.name,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${preset.animationStyle.displayName} • ${preset.backgroundStyle.displayName}",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun StartupStudioOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) palette.accentContainer.copy(alpha = 0.55f) else palette.panelElevated,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) palette.accent else palette.borderSubtle
        ),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (selected) {
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.check(),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (selected) palette.textPrimary else palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun StartupStudioToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    enabled: Boolean = true
) {
    val palette = LocalAutoDeckTheme.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = if (enabled) palette.textPrimary else palette.textSecondary.copy(alpha = 0.6f)
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = palette.accent,
                uncheckedThumbColor = palette.textSecondary,
                uncheckedTrackColor = palette.panelElevated
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
fun SaveStartupPresetDialog(
    name: String,
    onNameChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelTop,
        title = {
            Text(
                text = stringResource(R.string.startup_studio_save_preset_title),
                color = palette.textPrimary
            )
        },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { onNameChange(it.take(StartupExperienceConfig.MAX_PRESET_NAME_LENGTH)) },
                label = { Text(stringResource(R.string.startup_studio_preset_name_label)) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary,
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = palette.borderSubtle,
                    focusedLabelColor = palette.accent,
                    unfocusedLabelColor = palette.textSecondary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("startup_studio_preset_name_input")
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = name.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("startup_studio_preset_confirm_save")
            ) {
                Text(stringResource(R.string.startup_studio_save_preset_action))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(
                    text = stringResource(R.string.theme_action_cancel),
                    color = palette.textSecondary
                )
            }
        }
    )
}

@Composable
fun DeleteStartupPresetDialog(
    presetName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAutoDeckTheme.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panelTop,
        title = {
            Text(
                text = stringResource(R.string.startup_studio_delete_preset_title),
                color = palette.textPrimary
            )
        },
        text = {
            Text(
                text = stringResource(R.string.startup_studio_delete_preset_body, presetName),
                color = palette.textSecondary
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("startup_studio_preset_confirm_delete")
            ) {
                Text(stringResource(R.string.startup_studio_delete))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(
                    text = stringResource(R.string.theme_action_cancel),
                    color = palette.textSecondary
                )
            }
        }
    )
}
