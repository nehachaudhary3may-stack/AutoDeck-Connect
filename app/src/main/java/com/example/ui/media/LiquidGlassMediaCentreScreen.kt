package com.example.ui.media

import android.graphics.drawable.Drawable
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.audio.EqualizerUiState
import com.example.connectivity.BluetoothConnectivityState
import com.example.dock.ResolvedSmartDockApp
import com.example.dock.ResolvedUniversalDockItem
import com.example.dock.SmartAppDockConfig
import com.example.dock.SmartAppDockEngine
import com.example.dock.SmartAppDockEntry
import com.example.dock.SmartAppDockPosition
import com.example.dock.UniversalMediaDockKey
import com.example.launcher.InstalledApp
import com.example.media.MediaRepeatMode
import com.example.media.MediaSessionBridge
import com.example.media.MediaUiState
import com.example.music.UsbAudioTrack
import com.example.music.UsbMusicUiState
import com.example.system.LocalUiSoundFeedback
import com.example.system.SystemStatusState
import com.example.ui.dashboard.HomeMediaSourceResolver
import com.example.ui.dock.LiquidGlassDockSidebar
import com.example.ui.dock.UniversalMediaBrandGlyph
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.icons.StyledAppIcon
import com.example.ui.theme.LocalAutoDeckTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * AutoDeck Universal Media Centre — Full Apple CarPlay Liquid Glass Transformation.
 *
 * Key architectural redesign vs. earlier versions:
 * - NO opaque rectangular stage box hiding the background.
 * - Full-bleed blurred album artwork wallpaper fills 100% edge-to-edge behind EVERY element
 *   with dynamic crossfading (`850ms`), saturation boost, and Play/Pause atmospheric breathing.
 * - Every floating glass element (dock, back circle, source pill, Queue & Playlist pill,
 *   active mode chips, modals) actually samples and refracts the blurred wallpaper beneath it
 *   using our Android 10.1-safe `LocalLiquidGlassWallpaper` engine.
 * - Right-hand-drive Hyundai Creta optimized dock hosting Android Auto, Spotify, YouTube Music,
 *   Amazon Music, and Apple CarPlay with real installed icons and honest availability states.
 */
@Composable
fun LiquidGlassMediaCentreScreen(
    systemStatus: SystemStatusState,
    externalMediaState: MediaUiState,
    usbMusicState: UsbMusicUiState,
    bluetoothState: BluetoothConnectivityState,
    equalizerState: EqualizerUiState,
    dockConfig: SmartAppDockConfig,
    installedApps: List<InstalledApp>,
    onBack: () -> Unit,
    onOpenHome: () -> Unit,
    onOpenSoundStudio: () -> Unit,
    onOpenVisualizer: () -> Unit,
    onOpenMusicSources: () -> Unit,
    onOpenNotificationAccessSettings: () -> Unit,
    onOpenDockCustomizer: () -> Unit,
    onUpdateDockConfig: (SmartAppDockConfig) -> Unit,
    onLaunchDockApp: (ResolvedSmartDockApp) -> Unit,
    onSelectExternalSession: (String) -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavourite: (String) -> Unit,
    onPlayNativeTrack: (UsbAudioTrack, List<UsbAudioTrack>) -> Unit,
    modifier: Modifier = Modifier,
    onLaunchAndroidAuto: (() -> Unit)? = null,
    onLaunchAppleCarPlay: (() -> Unit)? = null,
    onOpenDockAppPicker: (() -> Unit)? = null
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val context = LocalContext.current

    val isNativeActive = remember(externalMediaState, usbMusicState.playback) {
        HomeMediaSourceResolver.isNativeUsbSourceActive(externalMediaState, usbMusicState.playback)
    }
    val effectiveMedia = remember(externalMediaState, usbMusicState.playback) {
        HomeMediaSourceResolver.resolveEffectiveMediaState(externalMediaState, usbMusicState.playback)
    }
    val isEmptyIdleState = !isNativeActive &&
        !effectiveMedia.isActiveSession &&
        !effectiveMedia.hasTrackMetadata

    val externalSourceType = remember(externalMediaState, bluetoothState.isA2dpActive, bluetoothState.connectedDevice) {
        MediaSessionBridge.classifyExternalAudioSource(
            mediaState = externalMediaState,
            isBluetoothA2dpActive = bluetoothState.isA2dpActive,
            isBluetoothConnected = bluetoothState.connectedDevice != null
        )
    }
    val adaptationMode = remember(externalMediaState, bluetoothState.isA2dpActive, bluetoothState.connectedDevice) {
        UniversalMediaAdaptation.resolveMode(
            externalMedia = externalMediaState,
            isBluetoothA2dpActive = bluetoothState.isA2dpActive,
            isBluetoothConnected = bluetoothState.connectedDevice != null
        )
    }
    val tokens = rememberLiquidGlassTokens(
        palette = palette,
        albumArt = effectiveMedia.albumArt,
        enabled = dockConfig.liquidGlassStyleEnabled
    )

    // Safely load active music app's genuine launcher icon off the main thread (never guessed!)
    val activeAppIcon by produceState<Drawable?>(
        initialValue = null,
        key1 = effectiveMedia.activePackageName
    ) {
        val pkg = effectiveMedia.activePackageName
        value = if (pkg.isNotBlank()) {
            withContext(Dispatchers.IO) {
                runCatching { context.packageManager.getApplicationIcon(pkg) }.getOrNull()
            }
        } else {
            null
        }
    }

    var showQueueDialog by remember { mutableStateOf(false) }
    var showMoreDialog by remember { mutableStateOf(false) }
    var integrationInfoItem by remember { mutableStateOf<ResolvedUniversalDockItem?>(null) }
    var externalLiked by remember(effectiveMedia.trackTitle, effectiveMedia.artistName) { mutableStateOf(false) }

    val currentNativeTrack = usbMusicState.playback.currentTrack
    val isFavourite = if (isNativeActive && currentNativeTrack != null) {
        currentNativeTrack.uriString in usbMusicState.favouriteUris
    } else {
        externalLiked
    }

    val effectiveShuffle = if (isNativeActive) usbMusicState.playback.shuffleEnabled else effectiveMedia.shuffleEnabled
    val effectiveRepeat = if (isNativeActive) usbMusicState.playback.repeatMode else effectiveMedia.repeatMode
    val activeProfileLabel = equalizerState.activeProfileDisplayName

    val handleSelectDockItem: (ResolvedUniversalDockItem) -> Unit = { item ->
        when {
            item.coreKey == UniversalMediaDockKey.ANDROID_AUTO -> {
                if (item.isInstalled && onLaunchAndroidAuto != null) {
                    onLaunchAndroidAuto()
                } else if (item.installedApp != null) {
                    onLaunchDockApp(
                        ResolvedSmartDockApp(
                            entry = SmartAppDockEntry(item.installedApp.packageName, item.installedApp.activityName, item.label),
                            installedApp = item.installedApp,
                            label = item.label,
                            isInstalled = true
                        )
                    )
                } else {
                    integrationInfoItem = item
                }
            }
            item.coreKey == UniversalMediaDockKey.APPLE_CARPLAY -> {
                if (item.isInstalled && onLaunchAppleCarPlay != null) {
                    onLaunchAppleCarPlay()
                } else if (item.installedApp != null) {
                    onLaunchDockApp(
                        ResolvedSmartDockApp(
                            entry = SmartAppDockEntry(item.installedApp.packageName, item.installedApp.activityName, item.label),
                            installedApp = item.installedApp,
                            label = item.label,
                            isInstalled = true
                        )
                    )
                } else {
                    integrationInfoItem = item
                }
            }
            item.isInstalled && item.installedApp != null -> {
                onLaunchDockApp(
                    ResolvedSmartDockApp(
                        entry = SmartAppDockEntry(item.installedApp.packageName, item.installedApp.activityName, item.label),
                        installedApp = item.installedApp,
                        label = item.label,
                        isInstalled = true
                    )
                )
            }
            else -> {
                integrationInfoItem = item
            }
        }
    }

    BackHandler(onBack = onBack)

    // FULL-BLEED DYNAMIC BLURRED ALBUM-ART WALLPAPER (OR ANIMATED AURORA FALLBACK)
    LiquidGlassBackdrop(
        tokens = tokens,
        blurredArtworkSource = effectiveMedia.albumArt,
        isPlaying = effectiveMedia.isPlaying,
        enabled = dockConfig.liquidGlassStyleEnabled,
        modifier = modifier.testTag("liquid_glass_media_centre_screen")
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .displayCutoutPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            val widthDp = maxWidth.value.toInt()
            val heightDp = maxHeight.value.toInt()
            val isWide = widthDp >= 720
            val isCompactHeight = heightDp <= 560
            val effectiveDockPosition = remember(dockConfig, widthDp) {
                SmartAppDockEngine.resolveLiquidMediaDockPosition(dockConfig, widthDp)
            }
            val showSideDock = dockConfig.isVisible && isWide && effectiveDockPosition.isVertical

            val dockBlock: @Composable () -> Unit = {
                LiquidGlassDockSidebar(
                    config = dockConfig,
                    effectivePosition = effectiveDockPosition,
                    systemStatus = systemStatus,
                    installedApps = installedApps,
                    externalMediaState = externalMediaState,
                    externalSourceType = externalSourceType,
                    tokens = tokens,
                    onSelectDockItem = handleSelectDockItem,
                    onSwapDockSide = { nextSide ->
                        onUpdateDockConfig(SmartAppDockEngine.applyManualPosition(dockConfig, nextSide))
                    },
                    onOpenHome = onOpenHome,
                    onOpenCustomize = onOpenDockCustomizer,
                    connectedPhoneBatteryPercent = bluetoothState.connectedPhoneBatteryPercent,
                    onOpenAppPicker = onOpenDockAppPicker
                )
            }

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(if (isCompactHeight) 12.dp else 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showSideDock && effectiveDockPosition == SmartAppDockPosition.LEFT) {
                    dockBlock()
                }

                // MAIN IMMERSIVE CARPLAY LIQUID GLASS STAGE — NO OPAQUE BOX, PURE FLOATING GLASS!
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = 2.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // 1. FLOATING TOP BAR: Back circle | Source Identity Pill | Queue & Playlist Pill
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            LiquidGlassCircleButton(
                                tokens = tokens,
                                diameter = 50.dp,
                                onClick = {
                                    playUiClick()
                                    onBack()
                                },
                                modifier = Modifier.testTag("liquid_media_back_button")
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaNavGlyphs.chevronLeft(),
                                    contentDescription = stringResource(R.string.cd_back),
                                    tint = tokens.iconPrimary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }

                            LiquidGlassPillButton(
                                tokens = tokens,
                                onClick = {
                                    playUiClick()
                                    if (isEmptyIdleState) onOpenMusicSources() else showQueueDialog = true
                                },
                                contentPadding = PaddingValues(start = 9.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                                modifier = Modifier.testTag("liquid_media_source_pill")
                            ) {
                                ActiveSourceIconBadge(
                                    icon = activeAppIcon,
                                    packageKey = effectiveMedia.activePackageName,
                                    appLabel = effectiveMedia.activeAppLabel,
                                    isPlaying = effectiveMedia.isPlaying,
                                    tokens = tokens
                                )
                                Text(
                                    text = when {
                                        isNativeActive -> "AutoDeck Music"
                                        effectiveMedia.activeAppLabel.isNotBlank() -> effectiveMedia.activeAppLabel
                                        effectiveMedia.isActiveSession -> "Active Media Session"
                                        else -> stringResource(R.string.liquid_media_select_source_cta)
                                    },
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp
                                    ),
                                    color = tokens.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (effectiveMedia.isPlaying) {
                                    LiquidGlassAudioBars(
                                        isPlaying = true,
                                        tint = tokens.iconPrimary,
                                        barCount = 3,
                                        modifier = Modifier.size(width = 16.dp, height = 14.dp)
                                    )
                                }
                            }
                        }

                        LiquidGlassPillButton(
                            tokens = tokens,
                            onClick = {
                                playUiClick()
                                showQueueDialog = true
                            },
                            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("liquid_media_queue_button")
                        ) {
                            Text(
                                text = stringResource(R.string.liquid_media_queue_pill),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = if (isCompactHeight) 15.sp else 17.sp
                                ),
                                color = tokens.textPrimary,
                                maxLines = 1
                            )
                        }
                    }

                    // Mode A / B automatic projection indicator (only visible when projection active)
                    if (adaptationMode != InterfaceAdaptationMode.NATIVE_AUTODECK) {
                        Spacer(Modifier.height(6.dp))
                        LiquidGlassAdaptationBanner(
                            mode = adaptationMode,
                            tokens = tokens
                        )
                    }

                    // 2. IMMERSIVE CENTER STAGE — Floating directly over full-bleed blurred wallpaper
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedContent(
                            targetState = isEmptyIdleState,
                            transitionSpec = {
                                (fadeIn(tween(420)) togetherWith fadeOut(tween(260))) using SizeTransform(clip = false)
                            },
                            label = "lg_hero_state",
                            modifier = Modifier.fillMaxSize()
                        ) { showEmpty ->
                            if (showEmpty) {
                                ReadyToPlayFloatingHero(
                                    tokens = tokens,
                                    isWide = isWide,
                                    isCompactHeight = isCompactHeight,
                                    hasNotificationAccess = externalMediaState.hasNotificationAccess,
                                    onSelectMusicSource = {
                                        playUiClick()
                                        onOpenMusicSources()
                                    },
                                    onOpenActiveApps = {
                                        playUiClick()
                                        showQueueDialog = true
                                    },
                                    onOpenNotificationAccess = {
                                        playUiClick()
                                        onOpenNotificationAccessSettings()
                                    }
                                )
                            } else {
                                ActivePlaybackFloatingHero(
                                    mediaState = effectiveMedia,
                                    isNativeActive = isNativeActive,
                                    tokens = tokens,
                                    isWide = isWide,
                                    isCompactHeight = isCompactHeight,
                                    onPrevious = { playUiClick(); onPrevious() },
                                    onPlayPause = { playUiClick(); onPlayPause() },
                                    onNext = { playUiClick(); onNext() }
                                )
                            }
                        }
                    }

                    // 3. FULL-WIDTH GLASS SCRUBBER + CENTERED CARPLAY ACTION BAR
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 6.dp else 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (!isEmptyIdleState) {
                            LiquidGlassProgressBar(
                                positionMs = effectiveMedia.positionMs,
                                durationMs = effectiveMedia.durationMs,
                                supportsSeek = effectiveMedia.supportsSeek || isNativeActive,
                                tokens = tokens,
                                onSeekTo = onSeekTo,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }

                        // Centered Apple CarPlay-inspired bottom glass action pills
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(
                                if (isCompactHeight) 12.dp else 14.dp,
                                Alignment.CenterHorizontally
                            )
                        ) {
                            LiquidGlassCircleButton(
                                tokens = tokens,
                                active = isFavourite,
                                enabled = !isEmptyIdleState,
                                diameter = 52.dp,
                                onClick = {
                                    playUiClick()
                                    if (isNativeActive && currentNativeTrack != null) {
                                        onToggleFavourite(currentNativeTrack.uriString)
                                    } else {
                                        externalLiked = !externalLiked
                                    }
                                },
                                modifier = Modifier.testTag("liquid_media_favourite_button")
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaNavGlyphs.check(),
                                    contentDescription = stringResource(R.string.liquid_media_favourite_cd),
                                    tint = if (isFavourite) tokens.activeContentInk else tokens.iconPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            LiquidGlassPillButton(
                                tokens = tokens,
                                active = effectiveShuffle,
                                enabled = !isEmptyIdleState,
                                minHeight = 52.dp,
                                onClick = {
                                    playUiClick()
                                    onToggleShuffle()
                                },
                                contentPadding = PaddingValues(horizontal = if (isWide) 28.dp else 18.dp, vertical = 10.dp),
                                modifier = Modifier.testTag("liquid_media_shuffle_button")
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaVehicleMediaGlyphs.shuffle(),
                                    contentDescription = stringResource(R.string.liquid_media_shuffle_cd),
                                    tint = if (effectiveShuffle) tokens.activeContentInk else tokens.iconPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            LiquidGlassPillButton(
                                tokens = tokens,
                                active = effectiveRepeat != MediaRepeatMode.OFF,
                                enabled = !isEmptyIdleState,
                                minHeight = 52.dp,
                                onClick = {
                                    playUiClick()
                                    onCycleRepeat()
                                },
                                contentPadding = PaddingValues(horizontal = if (isWide) 28.dp else 18.dp, vertical = 10.dp),
                                modifier = Modifier.testTag("liquid_media_repeat_button")
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaVehicleMediaGlyphs.repeat(),
                                    contentDescription = stringResource(R.string.liquid_media_repeat_cd),
                                    tint = if (effectiveRepeat != MediaRepeatMode.OFF) tokens.activeContentInk else tokens.iconPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                                if (effectiveRepeat == MediaRepeatMode.ONE) {
                                    Text(
                                        text = "1",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                        color = tokens.activeContentInk
                                    )
                                }
                            }

                            val soundStudioCd = stringResource(R.string.liquid_media_sound_studio_cd)
                            LiquidGlassCircleButton(
                                tokens = tokens,
                                diameter = 52.dp,
                                onClick = {
                                    playUiClick()
                                    onOpenSoundStudio()
                                },
                                modifier = Modifier
                                    .testTag("liquid_media_sound_studio_button")
                                    .semantics { contentDescription = soundStudioCd }
                            ) {
                                SpatialWavesGlyph(
                                    tint = tokens.iconPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            LiquidGlassCircleButton(
                                tokens = tokens,
                                diameter = 52.dp,
                                onClick = {
                                    playUiClick()
                                    showMoreDialog = true
                                },
                                modifier = Modifier.testTag("liquid_media_more_button")
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaNavGlyphs.moreVertical(),
                                    contentDescription = stringResource(R.string.liquid_media_more_options_title),
                                    tint = tokens.iconPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }

                if (showSideDock && effectiveDockPosition == SmartAppDockPosition.RIGHT) {
                    dockBlock()
                }
            }
        }
    }

    if (showQueueDialog) {
        LiquidGlassQueueAndAppsDialog(
            tokens = tokens,
            detectedSessions = externalMediaState.detectedSessions,
            activePackageName = externalMediaState.activePackageName,
            isNativeSourceActive = isNativeActive,
            nativeQueue = usbMusicState.playback.queue,
            currentNativeTrackId = currentNativeTrack?.uriString,
            hasNotificationAccess = externalMediaState.hasNotificationAccess,
            onSelectSession = onSelectExternalSession,
            onSelectNativeTrack = { track ->
                onPlayNativeTrack(track, usbMusicState.playback.queue)
            },
            onOpenNotificationAccessSettings = onOpenNotificationAccessSettings,
            onOpenMusicSources = onOpenMusicSources,
            onDismiss = { showQueueDialog = false }
        )
    }

    if (showMoreDialog) {
        LiquidGlassMoreOptionsDialog(
            tokens = tokens,
            dockConfig = dockConfig,
            effectiveDockPosition = SmartAppDockEngine.resolveLiquidMediaDockPosition(dockConfig, 1024),
            adaptationMode = adaptationMode,
            activeAudioProfileName = activeProfileLabel,
            isExternalAppActive = !isNativeActive && externalMediaState.isActiveSession,
            onOpenSoundStudio = onOpenSoundStudio,
            onOpenVisualizer = onOpenVisualizer,
            onOpenMusicSources = onOpenMusicSources,
            onOpenDockCustomizer = onOpenDockCustomizer,
            onUpdateDockConfig = onUpdateDockConfig,
            onDismiss = { showMoreDialog = false },
            onOpenDockAppPicker = onOpenDockAppPicker
        )
    }

    integrationInfoItem?.let { infoItem ->
        LiquidGlassIntegrationInfoDialog(
            tokens = tokens,
            item = infoItem,
            onOpenMusicSources = onOpenMusicSources,
            onDismiss = { integrationInfoItem = null }
        )
    }
}

/**
 * Pure Apple CarPlay reference composition:
 * Left side: Bold song title + `E` explicit badge, Artist, Album, and oversized floating
 * Previous / Play-Pause / Next transport buttons directly over the blurred wallpaper.
 * Right side: Prominent square Album Artwork with dynamic ambient shadow & subtle Play/Pause scale.
 */
@Composable
private fun ActivePlaybackFloatingHero(
    mediaState: MediaUiState,
    isNativeActive: Boolean,
    tokens: LiquidGlassTokens,
    isWide: Boolean,
    isCompactHeight: Boolean,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit
) {
    // Dynamic spring scale: full vivid presence when playing, relaxed settle when paused
    val artScale by animateFloatAsState(
        targetValue = if (mediaState.isPlaying) 1.0f else 0.94f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow),
        label = "lg_art_scale"
    )

    if (isWide) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = if (isCompactHeight) 14.dp else 22.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (isCompactHeight) 24.dp else 34.dp)
        ) {
            Column(
                modifier = Modifier.weight(1.18f),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TrackMetadataBlock(
                    mediaState = mediaState,
                    isNativeActive = isNativeActive,
                    tokens = tokens,
                    centered = true,
                    compact = isCompactHeight
                )
                Spacer(Modifier.height(if (isCompactHeight) 22.dp else 36.dp))
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    LiquidGlassTransportControls(
                        isPlaying = mediaState.isPlaying,
                        supportsPlayPause = mediaState.supportsPlayPause || isNativeActive,
                        supportsPrevious = mediaState.supportsSkipPrevious || isNativeActive,
                        supportsNext = mediaState.supportsSkipNext || isNativeActive,
                        tokens = tokens,
                        compact = isCompactHeight,
                        onPrevious = onPrevious,
                        onPlayPause = onPlayPause,
                        onNext = onNext
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(0.82f)
                    .fillMaxHeight()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                LiquidGlassAlbumArtworkCard(
                    mediaState = mediaState,
                    tokens = tokens,
                    modifier = Modifier
                        .fillMaxHeight(0.92f)
                        .aspectRatio(1f, matchHeightConstraintsFirst = true)
                        .graphicsLayer {
                            scaleX = artScale
                            scaleY = artScale
                        }
                )
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
        ) {
            LiquidGlassAlbumArtworkCard(
                mediaState = mediaState,
                tokens = tokens,
                modifier = Modifier
                    .widthIn(max = 260.dp)
                    .fillMaxWidth(0.76f)
                    .aspectRatio(1f)
                    .graphicsLayer {
                        scaleX = artScale
                        scaleY = artScale
                    }
            )
            TrackMetadataBlock(
                mediaState = mediaState,
                isNativeActive = isNativeActive,
                tokens = tokens,
                centered = true,
                compact = true
            )
            LiquidGlassTransportControls(
                isPlaying = mediaState.isPlaying,
                supportsPlayPause = mediaState.supportsPlayPause || isNativeActive,
                supportsPrevious = mediaState.supportsSkipPrevious || isNativeActive,
                supportsNext = mediaState.supportsSkipNext || isNativeActive,
                tokens = tokens,
                compact = true,
                onPrevious = onPrevious,
                onPlayPause = onPlayPause,
                onNext = onNext
            )
        }
    }
}

/**
 * Floating Ready-to-Play empty state sitting directly over the animated Liquid Glass aurora wallpaper.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReadyToPlayFloatingHero(
    tokens: LiquidGlassTokens,
    isWide: Boolean,
    isCompactHeight: Boolean,
    hasNotificationAccess: Boolean,
    onSelectMusicSource: () -> Unit,
    onOpenActiveApps: () -> Unit,
    onOpenNotificationAccess: () -> Unit
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_media_ready_hero_1798549390255)
    } else {
        null
    }

    val heroArtwork: @Composable (Modifier) -> Unit = { mod ->
        Box(
            modifier = mod
                .shadow(
                    elevation = 28.dp,
                    shape = RoundedCornerShape(28.dp),
                    ambientColor = tokens.accent.copy(alpha = 0.45f),
                    spotColor = Color.Black.copy(alpha = 0.56f),
                    clip = false
                )
                .clip(RoundedCornerShape(28.dp))
                .border(
                    width = 1.25.dp,
                    brush = Brush.linearGradient(
                        listOf(tokens.glassBorderHighlight, tokens.glassBorderEdge)
                    ),
                    shape = RoundedCornerShape(28.dp)
                )
                .testTag("liquid_media_album_artwork"),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = R.drawable.img_media_ready_hero_1798549390255,
                contentDescription = stringResource(R.string.liquid_media_ready_art_cd),
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }

    val copyAndActions: @Composable (Boolean) -> Unit = { centered ->
        Column(
            horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 10.dp else 14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiquidGlassAudioBars(
                    isPlaying = false,
                    tint = tokens.accent,
                    barCount = 5,
                    modifier = Modifier.size(width = 28.dp, height = 18.dp)
                )
                Text(
                    text = stringResource(R.string.liquid_media_ready_eyebrow),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                        fontSize = 11.sp
                    ),
                    color = tokens.accent
                )
            }

            Text(
                text = stringResource(R.string.liquid_media_idle_title),
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = if (isCompactHeight) 30.sp else 38.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp
                ),
                color = tokens.textPrimary,
                textAlign = if (centered) TextAlign.Center else TextAlign.Start,
                modifier = Modifier.testTag("liquid_media_track_title")
            )

            Text(
                text = stringResource(R.string.liquid_media_idle_subtitle),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = if (isCompactHeight) 15.sp else 17.sp,
                    lineHeight = 23.sp
                ),
                color = tokens.textSecondary,
                textAlign = if (centered) TextAlign.Center else TextAlign.Start,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 440.dp)
            )

            Spacer(Modifier.height(4.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp, if (centered) Alignment.CenterHorizontally else Alignment.Start),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiquidGlassPillButton(
                    tokens = tokens,
                    accentFilled = true,
                    onClick = onSelectMusicSource,
                    contentPadding = PaddingValues(horizontal = if (isCompactHeight) 18.dp else 24.dp, vertical = 12.dp),
                    modifier = Modifier.testTag("liquid_media_select_source_cta")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaVehicleMediaGlyphs.musicNote(),
                        contentDescription = null,
                        tint = tokens.onAccent,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = stringResource(R.string.liquid_media_select_source_cta),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        ),
                        color = tokens.onAccent,
                        maxLines = 1
                    )
                }

                LiquidGlassPillButton(
                    tokens = tokens,
                    onClick = if (hasNotificationAccess) onOpenActiveApps else onOpenNotificationAccess,
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                    modifier = Modifier.testTag("liquid_media_ready_secondary_cta")
                ) {
                    Text(
                        text = if (hasNotificationAccess) {
                            stringResource(R.string.liquid_media_apps_cta)
                        } else {
                            stringResource(R.string.liquid_media_enable_access_short)
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = tokens.textPrimary,
                        maxLines = 1
                    )
                }
            }
        }
    }

    if (isWide) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = if (isCompactHeight) 16.dp else 26.dp, horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(32.dp)
        ) {
            Box(modifier = Modifier.weight(1.15f)) {
                copyAndActions(false)
            }
            Box(
                modifier = Modifier
                    .weight(0.85f)
                    .fillMaxHeight()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                heroArtwork(
                    Modifier
                        .fillMaxHeight(0.92f)
                        .aspectRatio(1f, matchHeightConstraintsFirst = true)
                )
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically)
        ) {
            heroArtwork(
                Modifier
                    .widthIn(max = 220.dp)
                    .fillMaxWidth(0.72f)
                    .aspectRatio(1f)
            )
            copyAndActions(true)
        }
    }
}

@Composable
private fun ActiveSourceIconBadge(
    icon: Drawable?,
    packageKey: String,
    appLabel: String,
    isPlaying: Boolean,
    tokens: LiquidGlassTokens
) {
    val coreMatch = remember(packageKey, appLabel) {
        val pkg = packageKey.lowercase()
        val lbl = appLabel.lowercase()
        UniversalMediaDockKey.entries.firstOrNull { core ->
            (pkg.isNotBlank() && core.packageHints.any { pkg.contains(it.lowercase()) }) ||
                (lbl.isNotBlank() && core.labelHints.any { lbl.contains(it.lowercase()) })
        }
    }
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = if (isPlaying) 0.16f else 0.10f)),
        contentAlignment = Alignment.Center
    ) {
        when {
            icon != null -> {
                StyledAppIcon(
                    drawable = icon,
                    contentDescription = "",
                    cacheKey = packageKey,
                    modifier = Modifier.size(22.dp)
                )
            }
            coreMatch != null -> {
                UniversalMediaBrandGlyph(
                    coreKey = coreMatch,
                    muted = false,
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                )
            }
            else -> {
                Icon(
                    imageVector = AutoDeckKiaVehicleMediaGlyphs.musicNote(),
                    contentDescription = null,
                    tint = tokens.iconPrimary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun TrackMetadataBlock(
    mediaState: MediaUiState,
    isNativeActive: Boolean,
    tokens: LiquidGlassTokens,
    centered: Boolean,
    compact: Boolean
) {
    val title = mediaState.trackTitle.ifBlank {
        if (mediaState.isActiveSession) "Live Audio Session" else stringResource(R.string.liquid_media_idle_title)
    }
    val artist = mediaState.artistName.ifBlank {
        if (isNativeActive) "AutoDeck Music" else mediaState.activeAppLabel.ifBlank { stringResource(R.string.liquid_media_idle_subtitle) }
    }
    val album = mediaState.albumName.trim()

    val textShadow = if (tokens.isLight) null else Shadow(
        color = Color.Black.copy(alpha = 0.28f),
        offset = Offset(0f, 2f),
        blurRadius = 10f
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
    ) {
        Row(
            modifier = if (centered) Modifier.fillMaxWidth() else Modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (centered) {
                Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
            } else {
                Arrangement.spacedBy(10.dp)
            }
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = if (compact) 28.sp else 36.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp,
                    shadow = textShadow
                ),
                color = tokens.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .testTag("liquid_media_track_title")
            )
            if (mediaState.isExplicit) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(tokens.textPrimary.copy(alpha = 0.90f))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "E",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold
                        ),
                        color = if (tokens.isLight) Color.White else Color(0xFF0A1424)
                    )
                }
            }
        }

        Text(
            text = artist,
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = if (compact) 20.sp else 24.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.2).sp,
                shadow = textShadow
            ),
            color = tokens.textPrimary.copy(alpha = 0.96f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("liquid_media_artist_name")
        )
        if (album.isNotBlank()) {
            Text(
                text = album,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = if (compact) 17.sp else 21.sp,
                    fontWeight = FontWeight.SemiBold,
                    shadow = textShadow
                ),
                color = tokens.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LiquidGlassAlbumArtworkCard(
    mediaState: MediaUiState,
    tokens: LiquidGlassTokens,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(26.dp)
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_media_ready_hero_1798549390255)
    } else {
        null
    }
    Box(
        modifier = modifier
            .shadow(
                elevation = 28.dp,
                shape = shape,
                ambientColor = tokens.artAmbientShadow,
                spotColor = Color.Black.copy(alpha = if (tokens.isLight) 0.24f else 0.62f),
                clip = false
            )
            .clip(shape)
            .background(Color.White.copy(alpha = if (tokens.isLight) 0.28f else 0.06f))
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        tokens.glassBorderHighlight.copy(alpha = if (tokens.isLight) 0.85f else 0.72f),
                        tokens.glassBorderEdge,
                        tokens.accent.copy(alpha = 0.30f)
                    )
                ),
                shape = shape
            )
            .testTag("liquid_media_album_artwork"),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = mediaState.albumArt,
            transitionSpec = { fadeIn(tween(450)) togetherWith fadeOut(tween(280)) },
            label = "liquid_art_fade"
        ) { bitmap ->
            if (bitmap != null && !bitmap.isRecycled) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = stringResource(R.string.cd_album_art),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                AsyncImage(
                    model = R.drawable.img_media_ready_hero_1798549390255,
                    contentDescription = stringResource(R.string.cd_album_art),
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
