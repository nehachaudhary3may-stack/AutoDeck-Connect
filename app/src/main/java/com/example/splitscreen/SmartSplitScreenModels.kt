package com.example.splitscreen

import androidx.compose.runtime.Immutable
import com.example.launcher.InstalledApp
import org.json.JSONObject

enum class SplitPaneModule(
    val key: String,
    val title: String,
    val subtitle: String
) {
    CLOCK("clock", "Clock", "Live dial using your active Clock Gallery style"),
    MUSIC("music", "Music Player", "Live playback metadata & transport controls"),
    TRIP("trip", "Trip Computer", "Live GPS speed, distance & session status"),
    WEATHER("weather", "Weather", "Live forecast or honest offline cached reading"),
    VEHICLE_CARE("vehicle_care", "Vehicle Care", "PUC, Insurance, RC & odometer summary"),
    CONNECTIVITY("connectivity", "Connectivity", "Live Bluetooth, Wi-Fi & network status"),
    QUICK_CONTROLS("quick_controls", "Quick Controls", "Mute, Day/Night theme, Voice & Screensaver"),
    APP_SHORTCUTS("app_shortcuts", "App Shortcuts", "Fast launch for installed apps");

    companion object {
        fun fromKey(key: String?): SplitPaneModule? =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) }
    }
}

enum class SplitRatioPreset(
    val key: String,
    val label: String,
    val leftWeight: Float,
    val rightWeight: Float
) {
    BALANCED_50_50("50_50", "50 / 50", 1.0f, 1.0f),
    LEFT_WIDE_60_40("60_40", "60 / 40", 1.5f, 1.0f),
    RIGHT_WIDE_40_60("40_60", "40 / 60", 1.0f, 1.5f);

    companion object {
        fun fromKey(key: String?): SplitRatioPreset =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: BALANCED_50_50
    }
}

enum class SplitScreenMode(val key: String, val label: String) {
    DUAL_PANE_COCKPIT("cockpit", "Dual-Pane Cockpit"),
    ANDROID_OS_SPLIT("android_split", "Android App Split");

    companion object {
        fun fromKey(key: String?): SplitScreenMode =
            entries.firstOrNull { it.key.equals(key?.trim(), ignoreCase = true) } ?: DUAL_PANE_COCKPIT
    }
}

enum class AppSplitSupportStatus(val label: String) {
    RESIZEABLE("Split-Ready"),
    RESIZEABLE_VIA_SDK("Likely Supported"),
    UNRESIZEABLE("Not Supported"),
    UNKNOWN("Unverified")
}

@Immutable
data class InstalledAppSplitCapability(
    val app: InstalledApp,
    val supportStatus: AppSplitSupportStatus,
    val reason: String,
    val targetSdkVersion: Int = 0
) {
    val isExplicitlyRestricted: Boolean
        get() = supportStatus == AppSplitSupportStatus.UNRESIZEABLE
}

enum class AppSplitFilter(val label: String) {
    ALL("All"),
    READY("Split-Ready"),
    RESTRICTED("Restricted / Check")
}

sealed interface SplitLaunchOutcome {
    data class LaunchedAdjacent(val appLabel: String) : SplitLaunchOutcome
    data class LaunchedNormally(val appLabel: String) : SplitLaunchOutcome
    data class RequiresSystemSplitMode(
        val app: InstalledApp,
        val reason: String
    ) : SplitLaunchOutcome
    data class UnsupportedApp(
        val app: InstalledApp,
        val reason: String
    ) : SplitLaunchOutcome
    data class Failed(val appLabel: String, val reason: String) : SplitLaunchOutcome
}

@Immutable
data class SmartSplitScreenConfig(
    val leftPane: SplitPaneModule = SplitPaneModule.CLOCK,
    val rightPane: SplitPaneModule = SplitPaneModule.MUSIC,
    val ratioPreset: SplitRatioPreset = SplitRatioPreset.BALANCED_50_50,
    val preferredMode: SplitScreenMode = SplitScreenMode.DUAL_PANE_COCKPIT,
    val lastPairedAppA: String = "",
    val lastPairedAppB: String = ""
) {
    fun swapped(): SmartSplitScreenConfig = copy(
        leftPane = rightPane,
        rightPane = leftPane,
        ratioPreset = when (ratioPreset) {
            SplitRatioPreset.LEFT_WIDE_60_40 -> SplitRatioPreset.RIGHT_WIDE_40_60
            SplitRatioPreset.RIGHT_WIDE_40_60 -> SplitRatioPreset.LEFT_WIDE_60_40
            SplitRatioPreset.BALANCED_50_50 -> SplitRatioPreset.BALANCED_50_50
        }
    )

    fun sanitized(): SmartSplitScreenConfig = if (leftPane == rightPane) {
        val fallbackRight = if (leftPane == SplitPaneModule.MUSIC) {
            SplitPaneModule.TRIP
        } else {
            SplitPaneModule.MUSIC
        }
        copy(rightPane = fallbackRight)
    } else {
        this
    }
}

object SmartSplitScreenCodec {
    fun encode(config: SmartSplitScreenConfig): String {
        val clean = config.sanitized()
        return JSONObject().apply {
            put("left", clean.leftPane.key)
            put("right", clean.rightPane.key)
            put("ratio", clean.ratioPreset.key)
            put("mode", clean.preferredMode.key)
            put("appA", clean.lastPairedAppA.trim().take(128))
            put("appB", clean.lastPairedAppB.trim().take(128))
        }.toString()
    }

    fun decode(rawJson: String?): SmartSplitScreenConfig {
        if (rawJson.isNullOrBlank()) return SmartSplitScreenConfig()
        return runCatching {
            val obj = JSONObject(rawJson)
            SmartSplitScreenConfig(
                leftPane = SplitPaneModule.fromKey(obj.optString("left")) ?: SplitPaneModule.CLOCK,
                rightPane = SplitPaneModule.fromKey(obj.optString("right")) ?: SplitPaneModule.MUSIC,
                ratioPreset = SplitRatioPreset.fromKey(obj.optString("ratio")),
                preferredMode = SplitScreenMode.fromKey(obj.optString("mode")),
                lastPairedAppA = obj.optString("appA", "").trim().take(128),
                lastPairedAppB = obj.optString("appB", "").trim().take(128)
            ).sanitized()
        }.getOrDefault(SmartSplitScreenConfig())
    }
}
