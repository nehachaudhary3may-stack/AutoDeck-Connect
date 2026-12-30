package com.example.ui.boot

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.example.boot.BootManagerConfig
import com.example.boot.BootManagerCoordinator
import com.example.boot.BootManagerStore
import com.example.boot.moveBootEntryPriority
import com.example.boot.sortedEnabledBootEntries
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SmartBootManagerRoute(
    installedApps: List<BootInstalledAppChoice>,
    onOpenAutoDeckScreen: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val store = remember(context) { BootManagerStore(context.applicationContext) }
    val scope = rememberCoroutineScope()

    var config by remember { mutableStateOf(store.load()) }
    var diagnostics by remember { mutableStateOf(BootManagerCoordinator.inspectDiagnostics(context)) }

    val saveAndRefresh: (BootManagerConfig) -> Unit = { next ->
        val clean = next.sanitized()
        store.save(clean)
        config = clean
    }

    SmartBootManagerContent(
        config = config,
        diagnostics = diagnostics,
        installedApps = installedApps,
        onUpdateConfig = saveAndRefresh,
        onMovePriority = { id, delta ->
            val moved = moveBootEntryPriority(config.startupEntries, id, delta)
            saveAndRefresh(config.copy(startupEntries = moved))
        },
        onRemoveEntry = { id ->
            val remaining = config.startupEntries.filterNot { it.id == id }
            saveAndRefresh(config.copy(startupEntries = remaining))
        },
        onAddEntry = { entry ->
            saveAndRefresh(config.copy(startupEntries = config.startupEntries + entry))
        },
        onRunEntryNow = { entry ->
            BootManagerCoordinator.launchStartupEntry(
                context = context,
                entry = entry,
                store = store,
                manualTrigger = true,
                onOpenAutoDeckScreen = onOpenAutoDeckScreen
            )
            config = store.load()
        },
        onRunManualStartupSequence = {
            val enabled = sortedEnabledBootEntries(config.startupEntries)
            if (enabled.isEmpty() && !config.resumeLastScreen) {
                Toast.makeText(context, "No startup screens or apps enabled yet.", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Running startup sequence...", Toast.LENGTH_SHORT).show()
                scope.launch {
                    if (config.startupDelaySeconds > 0) {
                        delay(minOf(config.startupDelaySeconds, 3) * 1000L)
                    }
                    if (enabled.isNotEmpty()) {
                        enabled.forEach { entry ->
                            BootManagerCoordinator.launchStartupEntry(
                                context = context,
                                entry = entry,
                                store = store,
                                manualTrigger = true,
                                onOpenAutoDeckScreen = onOpenAutoDeckScreen
                            )
                        }
                    } else if (config.resumeLastScreen && config.lastScreenRoute.isNotBlank()) {
                        onOpenAutoDeckScreen(config.lastScreenRoute)
                    }
                    config = store.load()
                    diagnostics = BootManagerCoordinator.inspectDiagnostics(context)
                }
            }
        },
        onOpenHomeSettings = {
            if (!BootManagerCoordinator.openHomeSettings(context)) {
                Toast.makeText(context, "Home settings unavailable on this head unit.", Toast.LENGTH_SHORT).show()
            }
        },
        onOpenBatterySettings = {
            if (!BootManagerCoordinator.openBatteryOptimizationSettings(context)) {
                Toast.makeText(context, "Battery settings unavailable on this head unit.", Toast.LENGTH_SHORT).show()
            }
        },
        onOpenAppInfoSettings = {
            if (!BootManagerCoordinator.openAppInfoSettings(context)) {
                Toast.makeText(context, "App info settings unavailable.", Toast.LENGTH_SHORT).show()
            }
        },
        onClearLogs = {
            config = store.clearLogs()
        },
        onBack = onBack,
        modifier = modifier
    )
}
