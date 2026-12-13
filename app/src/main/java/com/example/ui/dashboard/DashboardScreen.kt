package com.example.ui.dashboard

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.launcher.HomePage2TileId
import com.example.launcher.InstalledApp
import com.example.media.ExternalAudioSourceType
import com.example.media.MediaSessionBridge
import com.example.media.MediaUiState
import com.example.music.UsbMusicPlaybackState
import com.example.system.LocalUiSoundFeedback
import com.example.system.SystemStatusState
import com.example.system.VolumeUiState
import com.example.ui.components.AutoDeck2Header
import com.example.ui.components.OemAlbumArtPlaceholder
import com.example.ui.components.OemAndroidAutoEmblem
import com.example.ui.components.OemAppleCarPlayEmblem
import com.example.ui.components.OemPanelCard
import com.example.ui.components.OemPhoneEmblem
import com.example.ui.components.OemRadioEmblem
import com.example.ui.components.VolumePopupOverlay
import com.example.ui.music.NowPlayingMiniPlayerBar
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

/**
 * AutoDeck 2.0 Two-Page Swipe Home Screen:
 * - Header: Live Time | Live Date | Power, Phone, Wi-Fi, Bluetooth, Hamburger Menu
 * - Page 1 (Main Dashboard): Music | Apple CarPlay | Android Auto | Radio | Phone
 * - Page 2 (Smart Apps Dashboard): 6 vertical portrait cards in a 3-column × 2-row layout
 * - Page Indicator Dots: Smooth animated indicators supporting both swipe and tap navigation
 * - Bottom section: Voice Mic, Compass, Notifications | Centered slogan | Equalizer & Volume
 */
@Composable
fun DashboardScreen(
    systemStatus: SystemStatusState,
    mediaState: MediaUiState,
    volumeState: VolumeUiState,
    androidAutoSubLabel: String?,
    radioSubLabel: String?,
    phoneSubLabel: String?,
    appleCarPlaySubLabel: String? = null,
    onPowerClick: () -> Unit,
    onHeaderBluetoothClick: () -> Unit,
    onHeaderMenuClick: () -> Unit,
    onMediaHeaderClick: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaPrevious: () -> Unit,
    onMediaNext: () -> Unit,
    onMediaSeekTo: (Long) -> Unit,
    onAndroidAutoClick: () -> Unit,
    onRadioClick: () -> Unit,
    onPhoneClick: () -> Unit,
    onAppleCarPlayClick: () -> Unit = {},
    onVolumePercentChange: (Int) -> Unit,
    onToggleVolumeMute: () -> Unit,
    onRefreshVolume: () -> Unit,
    voiceCommandsEnabled: Boolean = true,
    isVoiceListening: Boolean = false,
    onVoiceMicClick: () -> Unit = {},
    onCompassClick: () -> Unit = {},
    notificationPanelEnabled: Boolean = true,
    notificationCount: Int = 0,
    onNotificationsClick: () -> Unit = {},
    isEqualizerActive: Boolean = false,
    onEqualizerClick: () -> Unit = {},
    resolvePage2InstalledApp: (HomePage2TileId) -> InstalledApp? = { null },
    onPage2TileClick: (HomePage2TileId) -> Unit = {},
    usbMusicPlayback: UsbMusicPlaybackState = UsbMusicPlaybackState(),
    onOpenMusicSources: () -> Unit = onMediaHeaderClick,
    onOpenUsbMusicPlayer: () -> Unit = onMediaHeaderClick,
    onMiniPlayerPlayPause: () -> Unit = onMediaPlayPause,
    onMiniPlayerNext: () -> Unit = onMediaNext,
    homeReturnTrigger: Int = 0,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val coroutineScope = rememberCoroutineScope()
    var showVolumePopup by remember { mutableStateOf(false) }

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 2 })

    LaunchedEffect(homeReturnTrigger) {
        if (homeReturnTrigger > 0) {
            showVolumePopup = false
            if (pagerState.currentPage != 0) {
                pagerState.animateScrollToPage(0)
            }
        }
    }

    LaunchedEffect(pagerState.currentPage) {
        showVolumePopup = false
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(palette.backgroundTop, palette.backgroundBottom)
                )
            )
    ) {
        ThemeDecorativeBackground(palette = palette)

        val isCompactHeight = maxHeight < 460.dp
        val isCompactWidth = maxWidth < 760.dp
        val outerHorizontalPad = if (isCompactWidth) 14.dp else 20.dp
        val cardGap = when {
            maxWidth < 760.dp -> 10.dp
            maxWidth < 960.dp -> 12.dp
            else -> 14.dp
        }

        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // HEADER matching IMAGE 1
            AutoDeck2Header(
                systemStatus = systemStatus,
                horizontalPadding = outerHorizontalPad,
                isCompactHeight = isCompactHeight,
                onPowerClick = {
                    showVolumePopup = false
                    onPowerClick()
                },
                onBluetoothClick = onHeaderBluetoothClick,
                onMenuClick = {
                    showVolumePopup = false
                    onHeaderMenuClick()
                }
            )

            // TWO-PAGE SWIPEABLE HOME AREA
            // Page 1: Music | Android Auto | Apple CarPlay | Radio | Phone
            // Page 2: 6 Full-Height Vertical Smart Apps Cards matching Page 1's exact card design
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                flingBehavior = PagerDefaults.flingBehavior(
                    state = pagerState,
                    snapPositionalThreshold = 0.35f
                ),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("home_horizontal_pager")
            ) { pageIndex ->
                val pageOffset = abs(
                    (pagerState.currentPage - pageIndex) + pagerState.currentPageOffsetFraction
                ).coerceIn(0f, 1f)
                val pageScale = 1f - (pageOffset * 0.03f)
                val pageAlpha = 1f - (pageOffset * 0.22f)

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = pageScale
                            scaleY = pageScale
                            alpha = pageAlpha
                        }
                        .padding(
                            horizontal = outerHorizontalPad,
                            vertical = if (isCompactHeight) 4.dp else 8.dp
                        )
                ) {
                    if (pageIndex == 0) {
                        val contentWidth = maxWidth
                        val contentHeight = maxHeight
                        val useSingleRowFiveCards = contentWidth >= 680.dp

                        if (useSingleRowFiveCards) {
                            val totalGaps = cardGap * 4
                            val usableWidth = (contentWidth - totalGaps).coerceAtLeast(320.dp)
                            val musicCardWidth = usableWidth * 0.32f
                            val shortcutCardWidth = usableWidth * 0.17f
                            val tightMusic = contentHeight < 300.dp || musicCardWidth < 310.dp
                            val tightShortcut = contentHeight < 300.dp || shortcutCardWidth < 146.dp

                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("home_page1_container"),
                                horizontalArrangement = Arrangement.spacedBy(cardGap)
                            ) {
                                // CARD 1 — MUSIC PLAYER (32%)
                                MusicPlayerCard(
                                    mediaState = mediaState,
                                    availableWidth = musicCardWidth,
                                    availableHeight = contentHeight,
                                    isCompact = tightMusic,
                                    onHeaderClick = onMediaHeaderClick,
                                    onPlayPause = onMediaPlayPause,
                                    onPrevious = onMediaPrevious,
                                    onNext = onMediaNext,
                                    onSeekTo = onMediaSeekTo,
                                    modifier = Modifier
                                        .weight(0.32f)
                                        .fillMaxHeight()
                                )

                                // CARD 2 — ANDROID AUTO (17%)
                                AndroidAutoHomeCard(
                                    subLabel = androidAutoSubLabel,
                                    availableWidth = shortcutCardWidth,
                                    availableHeight = contentHeight,
                                    isCompact = tightShortcut,
                                    onClick = onAndroidAutoClick,
                                    modifier = Modifier
                                        .weight(0.17f)
                                        .fillMaxHeight()
                                )

                                // CARD 3 — APPLE CARPLAY (17%)
                                AppleCarPlayHomeCard(
                                    subLabel = appleCarPlaySubLabel,
                                    availableWidth = shortcutCardWidth,
                                    availableHeight = contentHeight,
                                    isCompact = tightShortcut,
                                    onClick = onAppleCarPlayClick,
                                    modifier = Modifier
                                        .weight(0.17f)
                                        .fillMaxHeight()
                                )

                                // CARD 4 — RADIO (17%)
                                RadioHomeCard(
                                    subLabel = radioSubLabel,
                                    availableWidth = shortcutCardWidth,
                                    availableHeight = contentHeight,
                                    isCompact = tightShortcut,
                                    onClick = onRadioClick,
                                    modifier = Modifier
                                        .weight(0.17f)
                                        .fillMaxHeight()
                                )

                                // CARD 5 — PHONE (17%)
                                PhoneHomeCard(
                                    subLabel = phoneSubLabel,
                                    availableWidth = shortcutCardWidth,
                                    availableHeight = contentHeight,
                                    isCompact = tightShortcut,
                                    onClick = onPhoneClick,
                                    modifier = Modifier
                                        .weight(0.17f)
                                        .fillMaxHeight()
                                )
                            }
                        } else {
                            // Adaptive two-tier layout for narrow or portrait aspect ratios
                            val rowHeight = ((contentHeight - cardGap) / 2f).coerceAtLeast(130.dp)
                            val shortcutWidth = ((contentWidth - cardGap * 3) / 4f).coerceAtLeast(72.dp)
                            val tightShortcut = rowHeight < 220.dp || shortcutWidth < 130.dp

                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("home_page1_container"),
                                verticalArrangement = Arrangement.spacedBy(cardGap)
                            ) {
                                MusicPlayerCard(
                                    mediaState = mediaState,
                                    availableWidth = contentWidth,
                                    availableHeight = rowHeight,
                                    isCompact = true,
                                    onHeaderClick = onMediaHeaderClick,
                                    onPlayPause = onMediaPlayPause,
                                    onPrevious = onMediaPrevious,
                                    onNext = onMediaNext,
                                    onSeekTo = onMediaSeekTo,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(0.50f)
                                )

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(0.50f),
                                    horizontalArrangement = Arrangement.spacedBy(cardGap)
                                ) {
                                    AndroidAutoHomeCard(
                                        subLabel = androidAutoSubLabel,
                                        availableWidth = shortcutWidth,
                                        availableHeight = rowHeight,
                                        isCompact = tightShortcut,
                                        onClick = onAndroidAutoClick,
                                        modifier = Modifier
                                            .weight(0.25f)
                                            .fillMaxHeight()
                                    )
                                    AppleCarPlayHomeCard(
                                        subLabel = appleCarPlaySubLabel,
                                        availableWidth = shortcutWidth,
                                        availableHeight = rowHeight,
                                        isCompact = tightShortcut,
                                        onClick = onAppleCarPlayClick,
                                        modifier = Modifier
                                            .weight(0.25f)
                                            .fillMaxHeight()
                                    )
                                    RadioHomeCard(
                                        subLabel = radioSubLabel,
                                        availableWidth = shortcutWidth,
                                        availableHeight = rowHeight,
                                        isCompact = tightShortcut,
                                        onClick = onRadioClick,
                                        modifier = Modifier
                                            .weight(0.25f)
                                            .fillMaxHeight()
                                    )
                                    PhoneHomeCard(
                                        subLabel = phoneSubLabel,
                                        availableWidth = shortcutWidth,
                                        availableHeight = rowHeight,
                                        isCompact = tightShortcut,
                                        onClick = onPhoneClick,
                                        modifier = Modifier
                                            .weight(0.25f)
                                            .fillMaxHeight()
                                    )
                                }
                            }
                        }
                    } else {
                        HomePage2UtilitiesGrid(
                            resolveInstalledApp = resolvePage2InstalledApp,
                            onTileClick = { tileId ->
                                showVolumePopup = false
                                onPage2TileClick(tileId)
                            },
                            cardGap = cardGap,
                            isEqualizerActive = isEqualizerActive,
                            isVoiceListening = isVoiceListening,
                            isCompactHeight = isCompactHeight,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            // ELEGANT PAGE INDICATOR DOTS (swipe or tap to navigate between Page 1 and Page 2)
            HomePageIndicatorRow(
                currentPage = pagerState.currentPage,
                pageCount = 2,
                onSelectPage = { targetPage ->
                    if (targetPage != pagerState.currentPage) {
                        playUiClick()
                        showVolumePopup = false
                        coroutineScope.launch {
                            pagerState.animateScrollToPage(targetPage)
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = if (isCompactHeight) 2.dp else 4.dp)
            )

            // BOTTOM SECTION: Bottom-Left Voice Mic, Compass & Notifications + Centered Slogan + Bottom-Right Speaker / Volume Icon
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(
                        horizontal = outerHorizontalPad,
                        vertical = if (isCompactHeight) 6.dp else 12.dp
                    )
            ) {
                Row(
                    modifier = Modifier.align(Alignment.CenterStart),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (voiceCommandsEnabled) {
                        val micInteraction = remember { MutableInteractionSource() }
                        val micPressed by micInteraction.collectIsPressedAsState()
                        val micScale by animateFloatAsState(
                            targetValue = if (micPressed) 0.90f else 1f,
                            animationSpec = spring(stiffness = Spring.StiffnessMedium),
                            label = "voice_mic_btn_scale"
                        )
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .minimumInteractiveComponentSize()
                                .graphicsLayer {
                                    scaleX = micScale
                                    scaleY = micScale
                                }
                                .clip(CircleShape)
                                .background(
                                    if (isVoiceListening) {
                                        palette.accentContainer
                                    } else {
                                        palette.buttonSurface.copy(alpha = 0.88f)
                                    }
                                )
                                .border(
                                    BorderStroke(
                                        width = if (isVoiceListening) 1.6.dp else 1.dp,
                                        color = if (isVoiceListening) {
                                            palette.accent
                                        } else {
                                            palette.accent.copy(alpha = 0.45f)
                                        }
                                    ),
                                    CircleShape
                                )
                                .clickable(
                                    interactionSource = micInteraction,
                                    indication = ripple(color = palette.accent.copy(alpha = 0.30f)),
                                    onClick = {
                                        playUiClick()
                                        showVolumePopup = false
                                        onVoiceMicClick()
                                    }
                                )
                                .testTag("home_voice_mic_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = stringResource(R.string.cd_voice_mic_button),
                                tint = if (isVoiceListening) palette.accent else palette.onButtonSurface,
                                modifier = Modifier.size(if (isCompactHeight) 24.dp else 26.dp)
                            )
                        }
                    }

                    val compassInteraction = remember { MutableInteractionSource() }
                    val compassPressed by compassInteraction.collectIsPressedAsState()
                    val compassScale by animateFloatAsState(
                        targetValue = if (compassPressed) 0.90f else 1f,
                        animationSpec = spring(stiffness = Spring.StiffnessMedium),
                        label = "compass_btn_scale"
                    )
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .minimumInteractiveComponentSize()
                            .graphicsLayer {
                                scaleX = compassScale
                                scaleY = compassScale
                            }
                            .clip(CircleShape)
                            .background(palette.buttonSurface.copy(alpha = 0.88f))
                            .border(
                                BorderStroke(
                                    width = 1.dp,
                                    color = palette.accent.copy(alpha = 0.45f)
                                ),
                                CircleShape
                            )
                            .clickable(
                                interactionSource = compassInteraction,
                                indication = ripple(color = palette.accent.copy(alpha = 0.30f)),
                                onClick = {
                                    playUiClick()
                                    showVolumePopup = false
                                    onCompassClick()
                                }
                            )
                            .testTag("home_compass_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Explore,
                            contentDescription = stringResource(R.string.cd_compass_button),
                            tint = palette.onButtonSurface,
                            modifier = Modifier.size(if (isCompactHeight) 24.dp else 26.dp)
                        )
                    }

                    if (notificationPanelEnabled) {
                        val notifInteraction = remember { MutableInteractionSource() }
                        val notifPressed by notifInteraction.collectIsPressedAsState()
                        val notifScale by animateFloatAsState(
                            targetValue = if (notifPressed) 0.90f else 1f,
                            animationSpec = spring(stiffness = Spring.StiffnessMedium),
                            label = "notif_btn_scale"
                        )
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .minimumInteractiveComponentSize()
                                .graphicsLayer {
                                    scaleX = notifScale
                                    scaleY = notifScale
                                }
                                .testTag("home_notifications_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .background(palette.buttonSurface.copy(alpha = 0.88f))
                                    .border(
                                        BorderStroke(
                                            width = if (notificationCount > 0) 1.4.dp else 1.dp,
                                            color = if (notificationCount > 0) {
                                                palette.accent
                                            } else {
                                                palette.accent.copy(alpha = 0.45f)
                                            }
                                        ),
                                        CircleShape
                                    )
                                    .clickable(
                                        interactionSource = notifInteraction,
                                        indication = ripple(color = palette.accent.copy(alpha = 0.30f)),
                                        onClick = {
                                            playUiClick()
                                            showVolumePopup = false
                                            onNotificationsClick()
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Notifications,
                                    contentDescription = stringResource(R.string.cd_notifications_button),
                                    tint = palette.onButtonSurface,
                                    modifier = Modifier.size(if (isCompactHeight) 22.dp else 24.dp)
                                )
                            }
                            if (notificationCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(palette.accent),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (notificationCount > 9) "9+" else notificationCount.toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = palette.onAccent,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                if (usbMusicPlayback.currentTrack != null) {
                    NowPlayingMiniPlayerBar(
                        playback = usbMusicPlayback,
                        onOpenFullPlayer = {
                            showVolumePopup = false
                            onOpenUsbMusicPlayer()
                        },
                        onPlayPause = onMiniPlayerPlayPause,
                        onNext = onMiniPlayerNext,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = if (isCompactWidth) 164.dp else 174.dp)
                    )
                } else {
                    Text(
                        text = stringResource(R.string.home_slogan),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = if (isCompactHeight) 16.sp else 20.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.4.sp
                        ),
                        color = palette.textPrimary.copy(alpha = 0.94f),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = if (isCompactWidth) 164.dp else 174.dp)
                            .testTag("home_slogan_text")
                    )
                }

                Row(
                    modifier = Modifier.align(Alignment.CenterEnd),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val musicBtnInteraction = remember { MutableInteractionSource() }
                    val musicBtnPressed by musicBtnInteraction.collectIsPressedAsState()
                    val musicBtnScale by animateFloatAsState(
                        targetValue = if (musicBtnPressed) 0.90f else 1f,
                        animationSpec = spring(stiffness = Spring.StiffnessMedium),
                        label = "music_btn_scale"
                    )
                    val isMusicActive = usbMusicPlayback.isPlaying
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .minimumInteractiveComponentSize()
                            .graphicsLayer {
                                scaleX = musicBtnScale
                                scaleY = musicBtnScale
                            }
                            .clip(CircleShape)
                            .background(
                                if (isMusicActive) {
                                    palette.accentContainer
                                } else {
                                    palette.buttonSurface.copy(alpha = 0.88f)
                                }
                            )
                            .border(
                                BorderStroke(
                                    width = if (isMusicActive) 1.5.dp else 1.dp,
                                    color = if (isMusicActive) {
                                        palette.accent
                                    } else {
                                        palette.accent.copy(alpha = 0.45f)
                                    }
                                ),
                                CircleShape
                            )
                            .clickable(
                                interactionSource = musicBtnInteraction,
                                indication = ripple(color = palette.accent.copy(alpha = 0.30f)),
                                onClick = {
                                    playUiClick()
                                    showVolumePopup = false
                                    onOpenMusicSources()
                                }
                            )
                            .testTag("home_music_player_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LibraryMusic,
                            contentDescription = stringResource(R.string.cd_open_usb_music_player),
                            tint = if (isMusicActive) palette.accent else palette.onButtonSurface,
                            modifier = Modifier.size(if (isCompactHeight) 22.dp else 24.dp)
                        )
                    }

                    val eqInteraction = remember { MutableInteractionSource() }
                    val eqPressed by eqInteraction.collectIsPressedAsState()
                    val eqScale by animateFloatAsState(
                        targetValue = if (eqPressed) 0.90f else 1f,
                        animationSpec = spring(stiffness = Spring.StiffnessMedium),
                        label = "eq_btn_scale"
                    )
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .minimumInteractiveComponentSize()
                            .graphicsLayer {
                                scaleX = eqScale
                                scaleY = eqScale
                            }
                            .clip(CircleShape)
                            .background(
                                if (isEqualizerActive) {
                                    palette.accentContainer
                                } else {
                                    palette.buttonSurface.copy(alpha = 0.88f)
                                }
                            )
                            .border(
                                BorderStroke(
                                    width = if (isEqualizerActive) 1.5.dp else 1.dp,
                                    color = if (isEqualizerActive) {
                                        palette.accent
                                    } else {
                                        palette.accent.copy(alpha = 0.45f)
                                    }
                                ),
                                CircleShape
                            )
                            .clickable(
                                interactionSource = eqInteraction,
                                indication = ripple(color = palette.accent.copy(alpha = 0.30f)),
                                onClick = {
                                    playUiClick()
                                    showVolumePopup = false
                                    onEqualizerClick()
                                }
                            )
                            .testTag("home_equalizer_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = stringResource(R.string.cd_equalizer_button),
                            tint = if (isEqualizerActive) palette.accent else palette.onButtonSurface,
                            modifier = Modifier.size(if (isCompactHeight) 22.dp else 24.dp)
                        )
                    }

                    val volInteraction = remember { MutableInteractionSource() }
                    val volPressed by volInteraction.collectIsPressedAsState()
                    val volScale by animateFloatAsState(
                        targetValue = if (volPressed) 0.90f else 1f,
                        animationSpec = spring(stiffness = Spring.StiffnessMedium),
                        label = "volume_btn_scale"
                    )
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .minimumInteractiveComponentSize()
                            .graphicsLayer {
                                scaleX = volScale
                                scaleY = volScale
                            }
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(
                                interactionSource = volInteraction,
                                indication = ripple(color = palette.accent.copy(alpha = 0.25f)),
                                onClick = {
                                    playUiClick()
                                    onRefreshVolume()
                                    showVolumePopup = !showVolumePopup
                                }
                            )
                            .testTag("bottom_volume_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        val speakerIcon = when {
                            volumeState.isMuted || volumeState.volumePercent == 0 ->
                                Icons.AutoMirrored.Rounded.VolumeOff
                            volumeState.volumePercent < 45 ->
                                Icons.AutoMirrored.Rounded.VolumeDown
                            else ->
                                Icons.AutoMirrored.Rounded.VolumeUp
                        }
                        Icon(
                            imageVector = speakerIcon,
                            contentDescription = stringResource(R.string.cd_volume_button),
                            tint = palette.iconPrimary,
                            modifier = Modifier.size(if (isCompactHeight) 28.dp else 32.dp)
                        )
                    }
                }
            }
        }

        // Floating Volume Popup Overlay (real Android media volume)
        VolumePopupOverlay(
            visible = showVolumePopup,
            volumeState = volumeState,
            onVolumePercentChange = onVolumePercentChange,
            onToggleMute = onToggleVolumeMute,
            onDismiss = { showVolumePopup = false }
        )
    }
}

@Composable
private fun HomePageIndicatorRow(
    currentPage: Int,
    pageCount: Int,
    onSelectPage: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current

    Row(
        modifier = modifier.testTag("home_page_indicator_row"),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(pageCount) { index ->
            val isSelected = currentPage == index
            val dotWidth by animateDpAsState(
                targetValue = if (isSelected) 24.dp else 8.dp,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "page_indicator_width_$index"
            )
            val dotColor by animateColorAsState(
                targetValue = if (isSelected) {
                    palette.accent
                } else {
                    palette.textSecondary.copy(alpha = 0.42f)
                },
                label = "page_indicator_color_$index"
            )
            val contentDesc = if (index == 0) {
                stringResource(R.string.cd_home_page_dashboard)
            } else {
                stringResource(R.string.cd_home_page_utilities)
            }

            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable(
                        onClickLabel = contentDesc,
                        onClick = { onSelectPage(index) }
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .testTag("home_page_indicator_$index"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(dotWidth)
                        .height(7.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
        }
    }
}

@Composable
private fun MusicPlayerCard(
    mediaState: MediaUiState,
    availableWidth: Dp,
    availableHeight: Dp,
    isCompact: Boolean,
    onHeaderClick: () -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val tightVertical = availableHeight < 205.dp
    val cardPadH = if (isCompact) 14.dp else 18.dp
    val cardPadV = when {
        tightVertical -> 8.dp
        isCompact -> 12.dp
        else -> 18.dp
    }
    val artworkSize = minOf(availableHeight * 0.34f, availableWidth * 0.34f)
        .coerceIn(if (tightVertical) 44.dp else 60.dp, 124.dp)
    val playButtonSize = when {
        tightVertical -> 48.dp
        isCompact -> 50.dp
        else -> 62.dp
    }

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(mediaState.progressFraction) }

    LaunchedEffect(mediaState.progressFraction, isScrubbing) {
        if (!isScrubbing) {
            scrubFraction = mediaState.progressFraction
        }
    }

    OemPanelCard(
        modifier = modifier.testTag("media_panel_card"),
        cornerRadius = 18.dp,
        onClick = onHeaderClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = cardPadH, vertical = cardPadV),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Row: Album Artwork + USB Music Pill + Song Title & Artist
            val headerInteraction = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(
                        interactionSource = headerInteraction,
                        indication = ripple(color = palette.accent.copy(alpha = 0.18f)),
                        onClick = {
                            playUiClick()
                            onHeaderClick()
                        }
                    )
                    .padding(2.dp)
                    .testTag("media_header_area"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(artworkSize)
                        .clip(RoundedCornerShape(12.dp))
                        .border(BorderStroke(1.dp, palette.borderSubtle), RoundedCornerShape(12.dp))
                ) {
                    AnimatedContent(
                        targetState = mediaState.albumArt,
                        transitionSpec = {
                            fadeIn(tween(240)) togetherWith fadeOut(tween(180))
                        },
                        label = "album_art_crossfade"
                    ) { bitmap ->
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = stringResource(R.string.cd_album_art),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            OemAlbumArtPlaceholder()
                        }
                    }
                }

                Spacer(modifier = Modifier.width(if (isCompact) 12.dp else 16.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    val isDemoLabel = mediaState.activeAppLabel.equals("Demo Music", ignoreCase = true)
                    val isUsbLabel = mediaState.activeAppLabel.equals("USB Music", ignoreCase = true)
                    val detectedExternalType = MediaSessionBridge.classifyExternalAudioSource(
                        mediaState = mediaState,
                        isBluetoothA2dpActive = false,
                        isBluetoothConnected = false
                    )
                    val sourceBadgeLabel = when {
                        isDemoLabel -> stringResource(R.string.media_open_demo_music_badge)
                        isUsbLabel -> stringResource(R.string.media_open_usb_music_badge)
                        detectedExternalType == ExternalAudioSourceType.ANDROID_AUTO ->
                            stringResource(R.string.media_open_android_auto_badge)
                        detectedExternalType == ExternalAudioSourceType.APPLE_CARPLAY ->
                            stringResource(R.string.media_open_apple_carplay_badge)
                        detectedExternalType == ExternalAudioSourceType.BLUETOOTH_AUDIO ->
                            stringResource(R.string.media_open_bt_music_badge)
                        else -> stringResource(R.string.media_open_music_sources_badge)
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.accent.copy(alpha = 0.16f))
                            .border(1.dp, palette.accent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                            .testTag("media_open_usb_music_badge"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LibraryMusic,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = sourceBadgeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.accent,
                            maxLines = 1
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(13.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(if (isCompact) 3.dp else 5.dp))

                    val primaryTitle = mediaState.trackTitle.ifBlank {
                        stringResource(R.string.media_usb_music_idle_title)
                    }
                    val secondarySubtitle = when {
                        mediaState.artistName.isNotBlank() -> mediaState.artistName
                        mediaState.isActiveSession && mediaState.activeAppLabel.isNotBlank() ->
                            mediaState.activeAppLabel
                        else -> stringResource(R.string.media_open_usb_music_hint)
                    }

                    Text(
                        text = primaryTitle,
                        style = if (isCompact) {
                            MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 18.sp
                            )
                        } else {
                            MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 22.sp
                            )
                        },
                        color = palette.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("media_track_title")
                    )

                    Spacer(modifier = Modifier.height(if (isCompact) 3.dp else 6.dp))

                    Text(
                        text = secondarySubtitle,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Normal,
                            fontSize = if (isCompact) 13.sp else 15.sp
                        ),
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("media_artist_subtitle")
                    )
                }
            }

            // Middle: Progress Bar
            Column(modifier = Modifier.fillMaxWidth()) {
                val canSeek = mediaState.isActiveSession && mediaState.durationMs > 0L
                Slider(
                    value = if (canSeek) scrubFraction else 0f,
                    onValueChange = { fraction ->
                        if (canSeek) {
                            isScrubbing = true
                            scrubFraction = fraction
                        }
                    },
                    onValueChangeFinished = {
                        if (canSeek) {
                            onSeekTo((scrubFraction * mediaState.durationMs).toLong())
                            isScrubbing = false
                        }
                    },
                    enabled = canSeek,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.iconPrimary,
                        activeTrackColor = palette.accent,
                        inactiveTrackColor = palette.sliderTrackBg,
                        disabledThumbColor = palette.iconPrimary.copy(alpha = 0.80f),
                        disabledActiveTrackColor = palette.accent.copy(alpha = 0.45f),
                        disabledInactiveTrackColor = palette.sliderTrackBg
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (tightVertical) Modifier.height(28.dp) else Modifier)
                        .testTag("media_progress_slider")
                )

                if (mediaState.durationMs > 0L && !tightVertical) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val shownMs = if (isScrubbing) {
                            (scrubFraction * mediaState.durationMs).toLong()
                        } else {
                            mediaState.positionMs
                        }
                        Text(
                            text = formatDurationMmSs(shownMs),
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = palette.textSecondary
                        )
                        Text(
                            text = formatDurationMmSs(mediaState.durationMs),
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = palette.textSecondary
                        )
                    }
                }
            }

            // Bottom: Previous | Circled Play/Pause | Next
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        playUiClick()
                        onPrevious()
                    },
                    modifier = Modifier
                        .size(if (isCompact) 48.dp else 56.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("media_previous_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FastRewind,
                        contentDescription = stringResource(R.string.cd_previous_track),
                        tint = palette.iconPrimary,
                        modifier = Modifier.size(if (isCompact) 30.dp else 36.dp)
                    )
                }

                val playInteraction = remember { MutableInteractionSource() }
                val isPlayPressed by playInteraction.collectIsPressedAsState()
                val playScale by animateFloatAsState(
                    targetValue = if (isPlayPressed) 0.92f else 1f,
                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                    label = "play_button_scale"
                )
                Box(
                    modifier = Modifier
                        .size(playButtonSize)
                        .graphicsLayer {
                            scaleX = playScale
                            scaleY = playScale
                        }
                        .clip(CircleShape)
                        .border(BorderStroke(2.2.dp, palette.iconPrimary.copy(alpha = 0.94f)), CircleShape)
                        .background(palette.iconPrimary.copy(alpha = 0.06f))
                        .clickable(
                            interactionSource = playInteraction,
                            indication = ripple(color = palette.accent.copy(alpha = 0.30f)),
                            onClick = {
                                playUiClick()
                                onPlayPause()
                            }
                        )
                        .testTag("media_play_pause_button"),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(
                        targetState = mediaState.isPlaying,
                        transitionSpec = {
                            fadeIn(tween(150)) togetherWith fadeOut(tween(150))
                        },
                        label = "play_pause_icon"
                    ) { playing ->
                        Icon(
                            imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(R.string.cd_play_pause),
                            tint = palette.iconPrimary,
                            modifier = Modifier.size(if (isCompact) 30.dp else 36.dp)
                        )
                    }
                }

                IconButton(
                    onClick = {
                        playUiClick()
                        onNext()
                    },
                    modifier = Modifier
                        .size(if (isCompact) 48.dp else 56.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("media_next_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FastForward,
                        contentDescription = stringResource(R.string.cd_next_track),
                        tint = palette.iconPrimary,
                        modifier = Modifier.size(if (isCompact) 30.dp else 36.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AndroidAutoHomeCard(
    subLabel: String?,
    availableWidth: Dp,
    availableHeight: Dp,
    isCompact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val emblemSize = minOf(availableHeight * 0.35f, availableWidth * 0.62f).coerceIn(54.dp, 118.dp)

    OemShortcutTileCard(
        title = stringResource(R.string.panel_android_auto),
        subLabel = subLabel?.takeUnless { it.equals("Android Auto", ignoreCase = true) },
        isCompact = isCompact,
        testTag = "panel_android_auto_button",
        onClick = onClick,
        modifier = modifier
    ) {
        OemAndroidAutoEmblem(modifier = Modifier.size(emblemSize))
    }
}

@Composable
private fun RadioHomeCard(
    subLabel: String?,
    availableWidth: Dp,
    availableHeight: Dp,
    isCompact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val emblemSize = minOf(availableHeight * 0.35f, availableWidth * 0.62f).coerceIn(54.dp, 118.dp)

    OemShortcutTileCard(
        title = stringResource(R.string.panel_radio),
        subLabel = subLabel?.takeUnless { it.equals("Radio", ignoreCase = true) },
        isCompact = isCompact,
        testTag = "panel_radio_button",
        onClick = onClick,
        modifier = modifier
    ) {
        OemRadioEmblem(modifier = Modifier.size(emblemSize))
    }
}

@Composable
private fun PhoneHomeCard(
    subLabel: String?,
    availableWidth: Dp,
    availableHeight: Dp,
    isCompact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val emblemSize = minOf(availableHeight * 0.33f, availableWidth * 0.58f).coerceIn(52.dp, 112.dp)

    OemShortcutTileCard(
        title = stringResource(R.string.panel_phone),
        subLabel = subLabel?.takeUnless { it.equals("Phone", ignoreCase = true) },
        isCompact = isCompact,
        testTag = "panel_phone_button",
        onClick = onClick,
        modifier = modifier
    ) {
        OemPhoneEmblem(size = emblemSize)
    }
}

@Composable
private fun AppleCarPlayHomeCard(
    subLabel: String?,
    availableWidth: Dp,
    availableHeight: Dp,
    isCompact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val emblemSize = minOf(availableHeight * 0.33f, availableWidth * 0.58f).coerceIn(52.dp, 112.dp)

    OemShortcutTileCard(
        title = stringResource(R.string.panel_apple_carplay),
        subLabel = subLabel?.takeUnless {
            it.equals("Apple CarPlay", ignoreCase = true) || it.equals("CarPlay", ignoreCase = true)
        },
        isCompact = isCompact,
        testTag = "panel_apple_carplay_button",
        onClick = onClick,
        modifier = modifier
    ) {
        OemAppleCarPlayEmblem(size = emblemSize)
    }
}

@Composable
internal fun OemShortcutTileCard(
    title: String,
    subLabel: String?,
    isCompact: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    titleMaxLines: Int = 2,
    titleOverflow: TextOverflow = TextOverflow.Ellipsis,
    iconContent: @Composable () -> Unit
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
                .padding(horizontal = if (isCompact) 8.dp else 12.dp, vertical = if (isCompact) 12.dp else 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                iconContent()
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = if (isCompact) 15.sp else 18.sp,
                        lineHeight = if (isCompact) 19.sp else 22.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = palette.textPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = titleMaxLines,
                    overflow = titleOverflow,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!subLabel.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private fun formatDurationMmSs(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%d:%02d", minutes, seconds)
}
