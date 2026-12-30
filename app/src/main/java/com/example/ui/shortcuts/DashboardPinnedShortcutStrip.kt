package com.example.ui.shortcuts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.launcher.AutoDeckShortcutScreen
import com.example.launcher.InstalledApp
import com.example.launcher.ManagedShortcut
import com.example.launcher.ManagedShortcutKind
import com.example.system.LocalUiSoundFeedback
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.StyledAppIcon
import com.example.ui.theme.LocalAutoDeckTheme

/**
 * Compact horizontal pinned shortcut strip rendered on supported dashboard areas
 * (Home Strip, Apps Page Bar, and Control Centre 2.0) strictly when the user has
 * pinned at least one shortcut to that area.
 */
@Composable
fun DashboardPinnedShortcutStrip(
    shortcuts: List<ManagedShortcut>,
    installedApps: List<InstalledApp>,
    testTagPrefix: String,
    onLaunchShortcut: (ManagedShortcut) -> Unit,
    modifier: Modifier = Modifier
) {
    if (shortcuts.isEmpty()) return
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .testTag("${testTagPrefix}_strip"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        shortcuts.forEach { shortcut ->
            val resolvedApp = remember(shortcut, installedApps) {
                if (shortcut.kind == ManagedShortcutKind.INSTALLED_APP) {
                    installedApps.firstOrNull { it.packageName.equals(shortcut.targetId, ignoreCase = true) }
                } else null
            }
            val screen = remember(shortcut) {
                if (shortcut.kind == ManagedShortcutKind.AUTODECK_SCREEN) {
                    AutoDeckShortcutScreen.fromKey(shortcut.targetId)
                } else null
            }
            val available = resolvedApp != null || screen != null

            Surface(
                onClick = {
                    playUiClick()
                    onLaunchShortcut(shortcut)
                },
                shape = RoundedCornerShape(12.dp),
                color = palette.panelElevated,
                border = BorderStroke(
                    1.dp,
                    if (available) palette.borderSubtle else palette.accent.copy(alpha = 0.55f)
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .alpha(if (available) 1f else 0.7f)
                    .testTag("${testTagPrefix}_item_${shortcut.id}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (resolvedApp != null) {
                        StyledAppIcon(
                            drawable = resolvedApp.icon,
                            contentDescription = shortcut.label,
                            cacheKey = resolvedApp.packageName,
                            modifier = Modifier.size(20.dp)
                        )
                    } else if (screen != null) {
                        Icon(
                            imageVector = screenGlyph(screen),
                            contentDescription = shortcut.label,
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.warning(),
                            contentDescription = "Uninstalled app",
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Text(
                        text = if (available) shortcut.label else "${shortcut.label} (Missing)",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (available) palette.textPrimary else palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
