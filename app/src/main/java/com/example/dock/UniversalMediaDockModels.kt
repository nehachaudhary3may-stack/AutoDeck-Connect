package com.example.dock

import com.example.launcher.AppLauncherRepository
import com.example.launcher.InstalledApp
import com.example.media.ExternalAudioSourceType
import com.example.media.MediaUiState

/**
 * The 5 core Universal Media Centre dock entries requested for the head-unit sidebar.
 * Android Auto & Apple CarPlay are strictly modeled as projection integrations, NOT ordinary music apps.
 */
enum class UniversalMediaDockKey(
    val key: String,
    val displayName: String,
    val isProjectionIntegration: Boolean,
    val description: String,
    val packageHints: List<String>,
    val labelHints: List<String>
) {
    ANDROID_AUTO(
        key = "android_auto",
        displayName = "Android Auto",
        isProjectionIntegration = true,
        description = "Android Auto projection integration (uses installed Android Auto or compatible receiver bridge such as ZLink/Carlink/HUR).",
        packageHints = AppLauncherRepository.ANDROID_AUTO_PACKAGES,
        labelHints = listOf("android auto", "headunit", "zlink", "tlink", "carlink")
    ),
    SPOTIFY(
        key = "spotify",
        displayName = "Spotify",
        isProjectionIntegration = false,
        description = "Spotify music streaming app.",
        packageHints = listOf("com.spotify.music", "com.spotify.lite"),
        labelHints = listOf("spotify")
    ),
    YOUTUBE_MUSIC(
        key = "youtube_music",
        displayName = "YouTube Music",
        isProjectionIntegration = false,
        description = "YouTube Music streaming app.",
        packageHints = listOf("com.google.android.apps.youtube.music"),
        labelHints = listOf("youtube music", "yt music")
    ),
    AMAZON_MUSIC(
        key = "amazon_music",
        displayName = "Amazon Music",
        isProjectionIntegration = false,
        description = "Amazon Music streaming app.",
        packageHints = listOf("com.amazon.mp3"),
        labelHints = listOf("amazon music")
    ),
    APPLE_CARPLAY(
        key = "apple_carplay",
        displayName = "Apple CarPlay",
        isProjectionIntegration = true,
        description = "CarPlay receiver bridge integration (e.g., ZLink, TLink, Carlink, or AutoKit). This is not native Apple CarPlay certification.",
        packageHints = AppLauncherRepository.APPLE_CARPLAY_PACKAGES,
        labelHints = listOf("carplay", "speedplay", "autokit", "zlink", "tlink", "carlink")
    );

    companion object {
        val DEFAULT_ORDER: List<String> = entries.map { it.key }
        fun fromKey(key: String?): UniversalMediaDockKey? =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) }
    }
}

/** Honest availability & connection state for any dock item. Never fakes "Connected". */
enum class DockIntegrationStatus(val shortLabel: String) {
    PLAYING("Playing"),
    CONNECTED("Connected"),
    INSTALLED("Installed"),
    AVAILABLE("Available"),
    NOT_INSTALLED("Not installed")
}

data class ResolvedUniversalDockItem(
    val id: String,
    val label: String,
    val coreKey: UniversalMediaDockKey?,
    val installedApp: InstalledApp?,
    val isProjection: Boolean,
    val isInstalled: Boolean,
    val isAvailable: Boolean,
    val status: DockIntegrationStatus,
    val statusDetail: String,
    val packageName: String
)

object UniversalMediaDockResolver {

    /**
     * Resolves the ordered list of Universal Media Centre dock items.
     * Defaults cleanly to the 5 requested integrations:
     * Android Auto, Spotify, YouTube Music, Amazon Music, Apple CarPlay.
     * Respects custom reordering, hidden core keys, and user-added installed apps from [config].
     */
    fun resolveItems(
        config: SmartAppDockConfig,
        installedApps: List<InstalledApp>,
        externalMediaState: MediaUiState,
        externalSourceType: ExternalAudioSourceType
    ): List<ResolvedUniversalDockItem> {
        val activePkg = externalMediaState.activePackageName.lowercase()
        val orderedCoreKeys = config.universalDockOrder
            .mapNotNull { UniversalMediaDockKey.fromKey(it) }
            .distinct()
            .ifEmpty { UniversalMediaDockKey.entries }

        val hiddenSet = config.hiddenUniversalDockKeys.map { it.lowercase() }.toSet()
        val coreItems = orderedCoreKeys
            .filterNot { it.key.lowercase() in hiddenSet }
            .map { core ->
                resolveCoreItem(
                    core = core,
                    installedApps = installedApps,
                    externalMediaState = externalMediaState,
                    activePkg = activePkg,
                    externalSourceType = externalSourceType
                )
            }

        val usedPackages = coreItems.mapNotNull { it.packageName.lowercase().takeIf { p -> p.isNotBlank() } }.toSet()
        val customExtras = config.pinnedApps
            .filter { entry ->
                val p = entry.cleanPackage.lowercase()
                p.isNotBlank() && p !in usedPackages &&
                    !matchesAnyCorePackage(p)
            }
            .mapNotNull { entry ->
                val match = installedApps.firstOrNull { it.packageName.equals(entry.cleanPackage, ignoreCase = true) }
                val isSessionPlaying = externalMediaState.isActiveSession &&
                    externalMediaState.isPlaying &&
                    entry.cleanPackage.equals(activePkg, ignoreCase = true)
                val isSessionActive = externalMediaState.isActiveSession &&
                    entry.cleanPackage.equals(activePkg, ignoreCase = true)
                val status = when {
                    isSessionPlaying -> DockIntegrationStatus.PLAYING
                    isSessionActive -> DockIntegrationStatus.CONNECTED
                    match != null -> DockIntegrationStatus.INSTALLED
                    else -> DockIntegrationStatus.NOT_INSTALLED
                }
                ResolvedUniversalDockItem(
                    id = "custom:${entry.cleanPackage}",
                    label = match?.label ?: entry.displayFallback,
                    coreKey = null,
                    installedApp = match,
                    isProjection = false,
                    isInstalled = match != null,
                    isAvailable = match != null,
                    status = status,
                    statusDetail = if (match != null) "Installed app shortcut" else "App not installed on this head unit",
                    packageName = entry.cleanPackage
                )
            }

        return coreItems + customExtras
    }

    private fun resolveCoreItem(
        core: UniversalMediaDockKey,
        installedApps: List<InstalledApp>,
        externalMediaState: MediaUiState,
        activePkg: String,
        externalSourceType: ExternalAudioSourceType
    ): ResolvedUniversalDockItem {
        val exactMatch = core.packageHints.firstNotNullOfOrNull { pkg ->
            installedApps.firstOrNull { it.packageName.equals(pkg, ignoreCase = true) }
        }
        val match = exactMatch ?: installedApps.firstOrNull { app ->
            val hay = "${app.label} ${app.packageName}".lowercase()
            core.labelHints.any { hint -> hay.contains(hint) }
        }

        val isSessionMatch = externalMediaState.isActiveSession && (
            (match != null && match.packageName.equals(activePkg, ignoreCase = true)) ||
                core.packageHints.any { hint -> activePkg.equals(hint, ignoreCase = true) } ||
                externalMediaState.detectedSessions.any { s ->
                    core.packageHints.any { hint -> s.packageName.equals(hint, ignoreCase = true) }
                }
            )
        val isSessionPlaying = externalMediaState.isPlaying && (
            (match != null && match.packageName.equals(activePkg, ignoreCase = true)) ||
                core.packageHints.any { hint -> activePkg.equals(hint, ignoreCase = true) }
            )

        val status = when (core) {
            UniversalMediaDockKey.ANDROID_AUTO -> when {
                externalSourceType == ExternalAudioSourceType.ANDROID_AUTO -> DockIntegrationStatus.CONNECTED
                match != null -> DockIntegrationStatus.AVAILABLE
                else -> DockIntegrationStatus.NOT_INSTALLED
            }
            UniversalMediaDockKey.APPLE_CARPLAY -> when {
                externalSourceType == ExternalAudioSourceType.APPLE_CARPLAY -> DockIntegrationStatus.CONNECTED
                match != null -> DockIntegrationStatus.AVAILABLE
                else -> DockIntegrationStatus.NOT_INSTALLED
            }
            else -> when {
                isSessionPlaying -> DockIntegrationStatus.PLAYING
                isSessionMatch -> DockIntegrationStatus.CONNECTED
                match != null -> DockIntegrationStatus.INSTALLED
                else -> DockIntegrationStatus.NOT_INSTALLED
            }
        }

        val detail = when (status) {
            DockIntegrationStatus.PLAYING -> "Currently playing audio via MediaSession."
            DockIntegrationStatus.CONNECTED -> if (core.isProjectionIntegration) {
                "Active projection integration detected."
            } else {
                "Active MediaSession detected."
            }
            DockIntegrationStatus.AVAILABLE -> if (core == UniversalMediaDockKey.APPLE_CARPLAY) {
                "Receiver bridge detected (${match?.label}). Not native Apple CarPlay certification."
            } else {
                "Projection app detected (${match?.label}). Connect phone to start."
            }
            DockIntegrationStatus.INSTALLED -> "Installed on this head unit. Tap to launch."
            DockIntegrationStatus.NOT_INSTALLED -> core.description
        }

        return ResolvedUniversalDockItem(
            id = "core:${core.key}",
            label = core.displayName,
            coreKey = core,
            installedApp = match,
            isProjection = core.isProjectionIntegration,
            isInstalled = match != null,
            isAvailable = match != null || status == DockIntegrationStatus.CONNECTED || status == DockIntegrationStatus.PLAYING,
            status = status,
            statusDetail = detail,
            packageName = match?.packageName ?: core.packageHints.firstOrNull().orEmpty()
        )
    }

    private fun matchesAnyCorePackage(lowerPkg: String): Boolean {
        return UniversalMediaDockKey.entries.any { core ->
            core.packageHints.any { hint -> lowerPkg.equals(hint, ignoreCase = true) }
        }
    }
}
