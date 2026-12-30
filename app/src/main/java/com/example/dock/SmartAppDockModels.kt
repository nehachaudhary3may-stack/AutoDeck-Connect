package com.example.dock

import com.example.launcher.AppLauncherRepository
import com.example.launcher.InstalledApp
import org.json.JSONArray
import org.json.JSONObject

enum class SmartAppDockPosition(
    val key: String,
    val label: String,
    val isVertical: Boolean
) {
    BOTTOM("bottom", "Bottom", false),
    TOP("top", "Top", false),
    LEFT("left", "Left", true),
    RIGHT("right", "Right", true);

    companion object {
        fun fromKey(key: String?): SmartAppDockPosition =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: BOTTOM
    }
}

enum class SmartAppDockIconSize(
    val key: String,
    val label: String,
    val iconDp: Int,
    val tileMinDp: Int
) {
    COMPACT("compact", "Compact", 30, 48),
    STANDARD("standard", "Standard", 38, 56),
    LARGE("large", "Large", 46, 66);

    companion object {
        fun fromKey(key: String?): SmartAppDockIconSize =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: STANDARD
    }
}

/**
 * Vehicle driving position used to pick the ergonomic default side dock edge.
 * Hyundai Creta in India defaults to Right-Hand Drive (RHD -> RIGHT dock edge).
 */
enum class DrivingSide(
    val key: String,
    val label: String,
    val defaultSideDockPosition: SmartAppDockPosition
) {
    RHD("rhd", "Right-Hand Drive (RHD)", SmartAppDockPosition.RIGHT),
    LHD("lhd", "Left-Hand Drive (LHD)", SmartAppDockPosition.LEFT);

    companion object {
        fun fromKey(key: String?): DrivingSide =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: RHD
    }
}

/** Visual density preset for the Liquid Glass Dock sidebar. */
enum class LiquidDockLayoutMode(
    val key: String,
    val label: String
) {
    COMPACT("compact", "Compact"),
    EXPANDED("expanded", "Expanded");

    companion object {
        fun fromKey(key: String?): LiquidDockLayoutMode =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: COMPACT
    }
}

data class SmartAppDockEntry(
    val packageName: String,
    val activityName: String = "",
    val fallbackLabel: String = ""
) {
    val cleanPackage: String get() = packageName.trim()
    val displayFallback: String get() = fallbackLabel.trim().ifBlank { cleanPackage }
}

data class ResolvedSmartDockApp(
    val entry: SmartAppDockEntry,
    val installedApp: InstalledApp?,
    val label: String,
    val isInstalled: Boolean
)

data class SmartAppDockConfig(
    val isVisible: Boolean = true,
    val position: SmartAppDockPosition = SmartAppDockPosition.BOTTOM,
    val iconSize: SmartAppDockIconSize = SmartAppDockIconSize.STANDARD,
    val showLabels: Boolean = true,
    val pinnedApps: List<SmartAppDockEntry> = emptyList(),
    val hasInitializedDefaults: Boolean = false,
    val drivingSide: DrivingSide = DrivingSide.RHD,
    val hasManualPositionOverride: Boolean = false,
    val layoutMode: LiquidDockLayoutMode = LiquidDockLayoutMode.COMPACT,
    val iconSpacingDp: Int = DEFAULT_ICON_SPACING_DP,
    val liquidGlassStyleEnabled: Boolean = true,
    val showClockInDock: Boolean = true,
    val showShortcutsInDock: Boolean = true,
    val universalDockOrder: List<String> = UniversalMediaDockKey.DEFAULT_ORDER,
    val hiddenUniversalDockKeys: Set<String> = emptySet()
) {
    fun sanitized(): SmartAppDockConfig {
        val unique = pinnedApps
            .filter { it.cleanPackage.isNotBlank() }
            .distinctBy { it.cleanPackage.lowercase() }
            .take(MAX_PINNED_APPS)
            .map {
                SmartAppDockEntry(
                    packageName = it.cleanPackage,
                    activityName = it.activityName.trim(),
                    fallbackLabel = it.fallbackLabel.trim()
                )
            }
        val cleanOrder = universalDockOrder
            .mapNotNull { UniversalMediaDockKey.fromKey(it)?.key }
            .distinct()
            .let { existing ->
                existing + UniversalMediaDockKey.DEFAULT_ORDER.filterNot { it in existing }
            }
        val cleanHidden = hiddenUniversalDockKeys
            .mapNotNull { UniversalMediaDockKey.fromKey(it)?.key }
            .toSet()
        return copy(
            pinnedApps = unique,
            iconSpacingDp = iconSpacingDp.coerceIn(MIN_ICON_SPACING_DP, MAX_ICON_SPACING_DP),
            universalDockOrder = cleanOrder,
            hiddenUniversalDockKeys = cleanHidden
        )
    }

    companion object {
        const val MAX_PINNED_APPS = 10
        const val DEFAULT_SEED_COUNT = 6
        const val SIDE_DOCK_MIN_WIDTH_DP = 720
        const val DEFAULT_ICON_SPACING_DP = 10
        const val MIN_ICON_SPACING_DP = 4
        const val MAX_ICON_SPACING_DP = 20
    }
}

object SmartAppDockCodec {
    private const val KEY_VISIBLE = "visible"
    private const val KEY_POSITION = "position"
    private const val KEY_ICON_SIZE = "iconSize"
    private const val KEY_SHOW_LABELS = "showLabels"
    private const val KEY_INITIALIZED = "initialized"
    private const val KEY_PINNED = "pinnedApps"
    private const val KEY_PACKAGE = "packageName"
    private const val KEY_ACTIVITY = "activityName"
    private const val KEY_LABEL = "fallbackLabel"
    private const val KEY_DRIVING_SIDE = "drivingSide"
    private const val KEY_MANUAL_POS_OVERRIDE = "hasManualPositionOverride"
    private const val KEY_LAYOUT_MODE = "layoutMode"
    private const val KEY_ICON_SPACING = "iconSpacingDp"
    private const val KEY_LIQUID_GLASS = "liquidGlassStyleEnabled"
    private const val KEY_SHOW_CLOCK = "showClockInDock"
    private const val KEY_SHOW_SHORTCUTS = "showShortcutsInDock"
    private const val KEY_UNIVERSAL_ORDER = "universalDockOrder"
    private const val KEY_UNIVERSAL_HIDDEN = "hiddenUniversalDockKeys"

    fun encode(config: SmartAppDockConfig): String {
        val safe = config.sanitized()
        val arr = JSONArray()
        safe.pinnedApps.forEach { entry ->
            arr.put(
                JSONObject().apply {
                    put(KEY_PACKAGE, entry.packageName)
                    put(KEY_ACTIVITY, entry.activityName)
                    put(KEY_LABEL, entry.fallbackLabel)
                }
            )
        }
        val orderArr = JSONArray().apply {
            safe.universalDockOrder.forEach { put(it) }
        }
        val hiddenArr = JSONArray().apply {
            safe.hiddenUniversalDockKeys.forEach { put(it) }
        }
        return JSONObject().apply {
            put(KEY_VISIBLE, safe.isVisible)
            put(KEY_POSITION, safe.position.key)
            put(KEY_ICON_SIZE, safe.iconSize.key)
            put(KEY_SHOW_LABELS, safe.showLabels)
            put(KEY_INITIALIZED, safe.hasInitializedDefaults)
            put(KEY_DRIVING_SIDE, safe.drivingSide.key)
            put(KEY_MANUAL_POS_OVERRIDE, safe.hasManualPositionOverride)
            put(KEY_LAYOUT_MODE, safe.layoutMode.key)
            put(KEY_ICON_SPACING, safe.iconSpacingDp)
            put(KEY_LIQUID_GLASS, safe.liquidGlassStyleEnabled)
            put(KEY_SHOW_CLOCK, safe.showClockInDock)
            put(KEY_SHOW_SHORTCUTS, safe.showShortcutsInDock)
            put(KEY_UNIVERSAL_ORDER, orderArr)
            put(KEY_UNIVERSAL_HIDDEN, hiddenArr)
            put(KEY_PINNED, arr)
        }.toString()
    }

    fun decode(raw: String?): SmartAppDockConfig {
        if (raw.isNullOrBlank()) return SmartAppDockConfig()
        return runCatching {
            val obj = JSONObject(raw)
            val entries = mutableListOf<SmartAppDockEntry>()
            val arr = obj.optJSONArray(KEY_PINNED)
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val pkg = item.optString(KEY_PACKAGE, "").trim()
                    if (pkg.isBlank()) continue
                    entries.add(
                        SmartAppDockEntry(
                            packageName = pkg,
                            activityName = item.optString(KEY_ACTIVITY, "").trim(),
                            fallbackLabel = item.optString(KEY_LABEL, "").trim()
                        )
                    )
                }
            }
            val orderList = mutableListOf<String>()
            val orderArr = obj.optJSONArray(KEY_UNIVERSAL_ORDER)
            if (orderArr != null) {
                for (i in 0 until orderArr.length()) {
                    val k = orderArr.optString(i, "").trim()
                    if (k.isNotBlank()) orderList.add(k)
                }
            }
            val hiddenSet = mutableSetOf<String>()
            val hiddenArr = obj.optJSONArray(KEY_UNIVERSAL_HIDDEN)
            if (hiddenArr != null) {
                for (i in 0 until hiddenArr.length()) {
                    val k = hiddenArr.optString(i, "").trim()
                    if (k.isNotBlank()) hiddenSet.add(k)
                }
            }
            SmartAppDockConfig(
                isVisible = obj.optBoolean(KEY_VISIBLE, true),
                position = SmartAppDockPosition.fromKey(obj.optString(KEY_POSITION, "")),
                iconSize = SmartAppDockIconSize.fromKey(obj.optString(KEY_ICON_SIZE, "")),
                showLabels = obj.optBoolean(KEY_SHOW_LABELS, true),
                pinnedApps = entries,
                hasInitializedDefaults = obj.optBoolean(KEY_INITIALIZED, false),
                drivingSide = DrivingSide.fromKey(obj.optString(KEY_DRIVING_SIDE, "")),
                hasManualPositionOverride = obj.optBoolean(KEY_MANUAL_POS_OVERRIDE, false),
                layoutMode = LiquidDockLayoutMode.fromKey(obj.optString(KEY_LAYOUT_MODE, "")),
                iconSpacingDp = obj.optInt(KEY_ICON_SPACING, SmartAppDockConfig.DEFAULT_ICON_SPACING_DP),
                liquidGlassStyleEnabled = obj.optBoolean(KEY_LIQUID_GLASS, true),
                showClockInDock = obj.optBoolean(KEY_SHOW_CLOCK, true),
                showShortcutsInDock = obj.optBoolean(KEY_SHOW_SHORTCUTS, true),
                universalDockOrder = orderList.ifEmpty { UniversalMediaDockKey.DEFAULT_ORDER },
                hiddenUniversalDockKeys = hiddenSet
            ).sanitized()
        }.getOrElse { SmartAppDockConfig() }
    }
}

object SmartAppDockEngine {

    /**
     * Vertical side docks (LEFT / RIGHT) require a landscape/wide display so the main
     * AutoDeck screen retains comfortable horizontal breathing room.
     */
    fun supportedPositions(maxWidthDp: Int): List<SmartAppDockPosition> =
        if (maxWidthDp >= SmartAppDockConfig.SIDE_DOCK_MIN_WIDTH_DP) {
            SmartAppDockPosition.entries
        } else {
            listOf(SmartAppDockPosition.BOTTOM, SmartAppDockPosition.TOP)
        }

    fun resolveEffectivePosition(
        requested: SmartAppDockPosition,
        maxWidthDp: Int
    ): SmartAppDockPosition {
        val supported = supportedPositions(maxWidthDp)
        return if (requested in supported) requested else SmartAppDockPosition.BOTTOM
    }

    /**
     * Resolves the floating side dock edge inside the Liquid Glass Media Centre.
     * - When the user has manually selected LEFT or RIGHT, that preference is strictly honored.
     * - Otherwise adapts automatically to [SmartAppDockConfig.drivingSide]
     *   (RHD Hyundai Creta -> RIGHT, LHD -> LEFT).
     * - Falls back cleanly to BOTTOM on narrow portrait viewports (< 720 dp).
     */
    fun resolveLiquidMediaDockPosition(
        config: SmartAppDockConfig,
        maxWidthDp: Int
    ): SmartAppDockPosition {
        val preferred = if (config.hasManualPositionOverride && config.position.isVertical) {
            config.position
        } else {
            config.drivingSide.defaultSideDockPosition
        }
        return resolveEffectivePosition(preferred, maxWidthDp)
    }

    /** Applies a manual dock edge selection and locks it against automatic driving-side overwrites. */
    fun applyManualPosition(
        config: SmartAppDockConfig,
        newPosition: SmartAppDockPosition
    ): SmartAppDockConfig {
        return config.copy(
            position = newPosition,
            hasManualPositionOverride = true
        )
    }

    /**
     * Updates the vehicle driving side (RHD / LHD). Never overwrites a manually saved
     * user dock position override.
     */
    fun applyDrivingSide(
        config: SmartAppDockConfig,
        drivingSide: DrivingSide
    ): SmartAppDockConfig {
        return if (config.hasManualPositionOverride) {
            config.copy(drivingSide = drivingSide)
        } else {
            config.copy(
                drivingSide = drivingSide,
                position = drivingSide.defaultSideDockPosition
            )
        }
    }

    /** Clears manual side override so the dock returns to automatic RHD/LHD ergonomics. */
    fun resetPositionToDrivingSide(config: SmartAppDockConfig): SmartAppDockConfig {
        return config.copy(
            hasManualPositionOverride = false,
            position = config.drivingSide.defaultSideDockPosition
        )
    }

    /**
     * Detects genuine installed Android applications suitable for an initial car dock
     * without inventing placeholders. Returns empty if no launchable apps are installed.
     */
    fun buildDefaultPins(installedApps: List<InstalledApp>): List<SmartAppDockEntry> {
        if (installedApps.isEmpty()) return emptyList()
        val chosen = mutableListOf<InstalledApp>()
        val usedPackages = mutableSetOf<String>()

        fun pickFirst(preferredPackages: List<String>, keywords: List<String>) {
            if (chosen.size >= SmartAppDockConfig.DEFAULT_SEED_COUNT) return
            val exact = preferredPackages.firstNotNullOfOrNull { pkg ->
                installedApps.firstOrNull {
                    it.packageName.equals(pkg, ignoreCase = true) &&
                        it.packageName.lowercase() !in usedPackages
                }
            }
            val match = exact ?: installedApps.firstOrNull { app ->
                app.packageName.lowercase() !in usedPackages &&
                    keywords.any { kw ->
                        "${app.label} ${app.packageName}".lowercase().contains(kw)
                    }
            }
            if (match != null) {
                chosen.add(match)
                usedPackages.add(match.packageName.lowercase())
            }
        }

        pickFirst(AppLauncherRepository.MAPS_PACKAGES, AppLauncherRepository.MAPS_KEYWORDS)
        pickFirst(AppLauncherRepository.MUSIC_PACKAGES, AppLauncherRepository.MUSIC_KEYWORDS)
        pickFirst(AppLauncherRepository.PHONE_PACKAGES, AppLauncherRepository.PHONE_KEYWORDS)
        pickFirst(AppLauncherRepository.RADIO_PACKAGES, AppLauncherRepository.RADIO_KEYWORDS)
        pickFirst(AppLauncherRepository.ANDROID_AUTO_PACKAGES, AppLauncherRepository.ANDROID_AUTO_KEYWORDS)
        pickFirst(AppLauncherRepository.YOUTUBE_PACKAGES, listOf("youtube"))
        pickFirst(AppLauncherRepository.VIDEO_PLAYER_PACKAGES, AppLauncherRepository.VIDEO_PLAYER_KEYWORDS)

        // Fill remaining slots with genuinely installed apps in alphabetical order
        for (app in installedApps) {
            if (chosen.size >= SmartAppDockConfig.DEFAULT_SEED_COUNT) break
            if (usedPackages.add(app.packageName.lowercase())) {
                chosen.add(app)
            }
        }

        return chosen.map {
            SmartAppDockEntry(
                packageName = it.packageName,
                activityName = it.activityName,
                fallbackLabel = it.label
            )
        }
    }

    fun resolveDisplayItems(
        config: SmartAppDockConfig,
        installedApps: List<InstalledApp>
    ): List<ResolvedSmartDockApp> {
        val byPackage = installedApps.associateBy { it.packageName.lowercase() }
        return config.pinnedApps.map { entry ->
            val match = byPackage[entry.packageName.lowercase()]
            ResolvedSmartDockApp(
                entry = entry,
                installedApp = match,
                label = match?.label ?: entry.displayFallback,
                isInstalled = match != null
            )
        }
    }

    fun addApp(config: SmartAppDockConfig, app: InstalledApp): SmartAppDockConfig {
        if (config.pinnedApps.any { it.packageName.equals(app.packageName, ignoreCase = true) }) {
            return config
        }
        if (config.pinnedApps.size >= SmartAppDockConfig.MAX_PINNED_APPS) {
            return config
        }
        val next = config.pinnedApps + SmartAppDockEntry(
            packageName = app.packageName,
            activityName = app.activityName,
            fallbackLabel = app.label
        )
        return config.copy(pinnedApps = next, hasInitializedDefaults = true).sanitized()
    }

    fun removeApp(config: SmartAppDockConfig, packageName: String): SmartAppDockConfig {
        val next = config.pinnedApps.filterNot {
            it.packageName.equals(packageName, ignoreCase = true)
        }
        return config.copy(pinnedApps = next, hasInitializedDefaults = true)
    }

    fun moveApp(config: SmartAppDockConfig, packageName: String, delta: Int): SmartAppDockConfig {
        val index = config.pinnedApps.indexOfFirst {
            it.packageName.equals(packageName, ignoreCase = true)
        }
        if (index < 0) return config
        val target = (index + delta).coerceIn(0, config.pinnedApps.lastIndex)
        if (target == index) return config
        val mutable = config.pinnedApps.toMutableList()
        val moved = mutable.removeAt(index)
        mutable.add(target, moved)
        return config.copy(pinnedApps = mutable, hasInitializedDefaults = true)
    }

    /** Moves an app directly to [targetIndex] (used by drag-and-drop reordering). */
    fun reorderApp(
        config: SmartAppDockConfig,
        packageName: String,
        targetIndex: Int
    ): SmartAppDockConfig {
        val currentIndex = config.pinnedApps.indexOfFirst {
            it.packageName.equals(packageName, ignoreCase = true)
        }
        if (currentIndex < 0) return config
        val clamped = targetIndex.coerceIn(0, config.pinnedApps.lastIndex)
        if (clamped == currentIndex) return config
        val mutable = config.pinnedApps.toMutableList()
        val moved = mutable.removeAt(currentIndex)
        mutable.add(clamped, moved)
        return config.copy(pinnedApps = mutable, hasInitializedDefaults = true)
    }

    fun toggleApp(config: SmartAppDockConfig, app: InstalledApp): SmartAppDockConfig {
        val exists = config.pinnedApps.any { it.packageName.equals(app.packageName, ignoreCase = true) }
        return if (exists) removeApp(config, app.packageName) else addApp(config, app)
    }

    fun resetToDefaults(
        config: SmartAppDockConfig,
        installedApps: List<InstalledApp>
    ): SmartAppDockConfig {
        return config.copy(
            pinnedApps = buildDefaultPins(installedApps),
            hasInitializedDefaults = true,
            hasManualPositionOverride = false,
            position = config.drivingSide.defaultSideDockPosition,
            layoutMode = LiquidDockLayoutMode.COMPACT,
            iconSpacingDp = SmartAppDockConfig.DEFAULT_ICON_SPACING_DP,
            liquidGlassStyleEnabled = true,
            showClockInDock = true,
            showShortcutsInDock = true,
            universalDockOrder = UniversalMediaDockKey.DEFAULT_ORDER,
            hiddenUniversalDockKeys = emptySet()
        ).sanitized()
    }

    /** Reorders one of the 5 core Universal Media Centre dock integrations up/down. */
    fun moveUniversalDockKey(config: SmartAppDockConfig, key: String, delta: Int): SmartAppDockConfig {
        val current = config.sanitized().universalDockOrder.toMutableList()
        val idx = current.indexOfFirst { it.equals(key, ignoreCase = true) }
        if (idx < 0) return config
        val target = (idx + delta).coerceIn(0, current.lastIndex)
        if (target == idx) return config
        val moved = current.removeAt(idx)
        current.add(target, moved)
        return config.copy(universalDockOrder = current)
    }

    /** Shows or hides one of the 5 core Universal Media Centre dock integrations. */
    fun toggleUniversalDockKeyVisible(config: SmartAppDockConfig, key: String): SmartAppDockConfig {
        val normalized = UniversalMediaDockKey.fromKey(key)?.key ?: return config
        val next = config.hiddenUniversalDockKeys.toMutableSet()
        if (!next.add(normalized)) {
            next.remove(normalized)
        }
        return config.copy(hiddenUniversalDockKeys = next)
    }
}
