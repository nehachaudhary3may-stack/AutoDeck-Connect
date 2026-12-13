package com.example.ui.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.OndemandVideo
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.launcher.HomePage2TileId
import com.example.launcher.InstalledApp
import com.example.ui.components.OemHomeTileEmblem
import com.example.ui.icons.StyledAppIcon

/**
 * Page 2 of AutoDeck 2.0 Home Screen — Smart Apps Dashboard.
 *
 * Visually identical to Page 1's vertical shortcut cards:
 * - Reuses Page 1's exact [OemShortcutTileCard] component (identical corner radius, panel
 *   gradient, border, specular highlight, padding, typography, icon placement, and animations).
 * - On standard automotive landscape screens (`contentWidth >= 680.dp`, matching Page 1's exact
 *   single-row breakpoint), displays all 6 full-height vertical cards in a single horizontal
 *   [Row] using the exact same [cardGap] as Page 1:
 *   1. Google Maps | 2. Compass | 3. Audio Equalizer | 4. Creta Offline Voice Assistant |
 *   5. Trip Computer | 6. Video Player
 * - Each card spans 100% of the dashboard height and ~16.7% of the usable width, matching
 *   Page 1's 17% full-height vertical cards in width, height, and aspect ratio.
 * - Never truncates any app name with ellipses (`titleMaxLines = Int.MAX_VALUE`,
 *   `titleOverflow = TextOverflow.Clip`).
 */
@Composable
fun HomePage2UtilitiesGrid(
    resolveInstalledApp: (HomePage2TileId) -> InstalledApp?,
    onTileClick: (HomePage2TileId) -> Unit,
    cardGap: Dp = 14.dp,
    isEqualizerActive: Boolean = false,
    isVoiceListening: Boolean = false,
    isCompactHeight: Boolean = false,
    modifier: Modifier = Modifier
) {
    val cards = remember { HomePage2TileId.defaultOrder }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize()
    ) {
        val contentWidth = maxWidth
        val contentHeight = maxHeight
        // Match Page 1's exact single-row breakpoint (`contentWidth >= 680.dp`)
        val useSingleRowSixCards = contentWidth >= 680.dp

        if (useSingleRowSixCards) {
            val totalGaps = cardGap * (cards.size - 1)
            val usableWidth = (contentWidth - totalGaps).coerceAtLeast(320.dp)
            val cardWidth = usableWidth / cards.size
            // Exact same compactness & emblem sizing formulas as Page 1's Apple CarPlay / Phone cards
            val tightShortcut = isCompactHeight || contentHeight < 300.dp || cardWidth < 146.dp
            val emblemSize = minOf(contentHeight * 0.33f, cardWidth * 0.58f).coerceIn(52.dp, 112.dp)

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("home_page2_container"),
                horizontalArrangement = Arrangement.spacedBy(cardGap)
            ) {
                cards.forEach { tileId ->
                    Page2VerticalOemCard(
                        tileId = tileId,
                        installedApp = resolveInstalledApp(tileId),
                        emblemSize = emblemSize,
                        isCompact = tightShortcut,
                        isEqualizerActive = isEqualizerActive,
                        isVoiceListening = isVoiceListening,
                        onClick = { onTileClick(tileId) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }
        } else {
            // Adaptive two-tier layout for narrow or portrait screens (mirroring Page 1's fallback)
            val rowHeight = ((contentHeight - cardGap) / 2f).coerceAtLeast(130.dp)
            val cardWidth = ((contentWidth - cardGap * 2) / 3f).coerceAtLeast(84.dp)
            val tightShortcut = rowHeight < 220.dp || cardWidth < 130.dp
            val emblemSize = minOf(rowHeight * 0.33f, cardWidth * 0.58f).coerceIn(48.dp, 96.dp)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("home_page2_container"),
                verticalArrangement = Arrangement.spacedBy(cardGap)
            ) {
                for (rowIndex in 0 until 2) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(0.50f),
                        horizontalArrangement = Arrangement.spacedBy(cardGap)
                    ) {
                        for (colIndex in 0 until 3) {
                            val tileId = cards[rowIndex * 3 + colIndex]
                            Page2VerticalOemCard(
                                tileId = tileId,
                                installedApp = resolveInstalledApp(tileId),
                                emblemSize = emblemSize,
                                isCompact = tightShortcut,
                                isEqualizerActive = isEqualizerActive,
                                isVoiceListening = isVoiceListening,
                                onClick = { onTileClick(tileId) },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Page2VerticalOemCard(
    tileId: HomePage2TileId,
    installedApp: InstalledApp?,
    emblemSize: Dp,
    isCompact: Boolean,
    isEqualizerActive: Boolean,
    isVoiceListening: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val title = stringResource(titleResFor(tileId))
    val subLabel = resolveSubLabel(
        tileId = tileId,
        title = title,
        installedApp = installedApp,
        isEqualizerActive = isEqualizerActive,
        isVoiceListening = isVoiceListening
    )
    val isHighlighted = (tileId == HomePage2TileId.AUDIO_EQUALIZER && isEqualizerActive) ||
        (tileId == HomePage2TileId.CRETA_VOICE && isVoiceListening)

    val useInstalledAppIcon = tileId != HomePage2TileId.VIDEO_PLAYER && installedApp?.icon != null
    OemShortcutTileCard(
        title = title,
        subLabel = subLabel,
        isCompact = isCompact,
        testTag = "page2_tile_${tileId.key}",
        onClick = onClick,
        modifier = modifier,
        titleMaxLines = Int.MAX_VALUE,
        titleOverflow = TextOverflow.Clip
    ) {
        if (useInstalledAppIcon && installedApp?.icon != null) {
            StyledAppIcon(
                drawable = installedApp.icon,
                contentDescription = title,
                cacheKey = installedApp.uniqueKey,
                modifier = Modifier.size(emblemSize)
            )
        } else {
            OemHomeTileEmblem(
                icon = vectorIconFor(tileId),
                contentDescription = title,
                size = emblemSize,
                isHighlighted = isHighlighted
            )
        }
    }
}

@Composable
private fun resolveSubLabel(
    tileId: HomePage2TileId,
    title: String,
    installedApp: InstalledApp?,
    isEqualizerActive: Boolean,
    isVoiceListening: Boolean
): String? = when (tileId) {
    HomePage2TileId.GOOGLE_MAPS -> installedApp?.label
        ?.takeIf { it.isNotBlank() && !it.equals(title, ignoreCase = true) }
    HomePage2TileId.VIDEO_PLAYER -> null
    HomePage2TileId.AUDIO_EQUALIZER -> if (isEqualizerActive) {
        stringResource(R.string.page2_badge_active)
    } else {
        null
    }
    HomePage2TileId.CRETA_VOICE -> if (isVoiceListening) {
        stringResource(R.string.page2_badge_listening)
    } else {
        null
    }
    else -> null
}

private fun titleResFor(tileId: HomePage2TileId): Int = when (tileId) {
    HomePage2TileId.GOOGLE_MAPS -> R.string.page2_card_google_maps
    HomePage2TileId.COMPASS -> R.string.page2_card_compass
    HomePage2TileId.AUDIO_EQUALIZER -> R.string.page2_card_audio_equalizer
    HomePage2TileId.CRETA_VOICE -> R.string.page2_card_creta_voice
    HomePage2TileId.TRIP_COMPUTER -> R.string.page2_card_trip_computer
    HomePage2TileId.VIDEO_PLAYER -> R.string.page2_card_video_player
}

private fun vectorIconFor(tileId: HomePage2TileId): ImageVector = when (tileId) {
    HomePage2TileId.GOOGLE_MAPS -> Icons.Rounded.Map
    HomePage2TileId.COMPASS -> Icons.Rounded.Explore
    HomePage2TileId.AUDIO_EQUALIZER -> Icons.Rounded.GraphicEq
    HomePage2TileId.CRETA_VOICE -> Icons.Rounded.Mic
    HomePage2TileId.TRIP_COMPUTER -> Icons.Rounded.Speed
    HomePage2TileId.VIDEO_PLAYER -> Icons.Rounded.OndemandVideo
}
