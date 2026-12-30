package com.example.widgets

import com.example.data.DocumentExpiryStatus
import com.example.data.VehicleCareHealthCalculator
import com.example.data.VehicleProfile
import com.example.media.MediaUiState
import com.example.system.SystemStatusState

data class SmartStackResolution(
    val activeType: AutoDeckWidgetType,
    val activeIndex: Int,
    val reasonLabel: String,
    val isContextOverride: Boolean
)

/**
 * Pure deterministic Smart Stack context resolver driven strictly by real AutoDeck state.
 * Never fabricates music, connectivity, reminder, or calendar events.
 */
object SmartStackResolver {

    const val CALENDAR_URGENT_WINDOW_MS: Long = 2L * 60L * 60L * 1000L // 2 hours

    fun resolve(
        config: SmartStackConfig,
        manualIndex: Int,
        autoIndex: Int,
        mediaState: MediaUiState,
        systemStatus: SystemStatusState,
        vehicleProfile: VehicleProfile,
        calendar: WidgetCalendarSnapshot,
        recentConnectivityChanged: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ): SmartStackResolution {
        val clean = config.sanitized()
        val members = clean.memberTypes

        // 1. Respect explicit user manual pick immediately if provided
        if (manualIndex in members.indices) {
            return SmartStackResolution(
                activeType = members[manualIndex],
                activeIndex = manualIndex,
                reasonLabel = "Manual",
                isContextOverride = false
            )
        }

        // 2. Context-aware real-state priority checks
        if (clean.prioritizeMusicPlayback && mediaState.isPlaying) {
            val idx = members.indexOf(AutoDeckWidgetType.MUSIC_PLAYER)
            if (idx >= 0) {
                return SmartStackResolution(
                    activeType = members[idx],
                    activeIndex = idx,
                    reasonLabel = "Now Playing",
                    isContextOverride = true
                )
            }
        }

        if (clean.prioritizeVehicleCare) {
            val hasUrgentDoc = VehicleCareHealthCalculator.computeLocalSummary(vehicleProfile)
                .trackedDocuments
                .any { doc ->
                    doc.status == DocumentExpiryStatus.EXPIRED ||
                        doc.status == DocumentExpiryStatus.EXPIRES_TODAY ||
                        doc.status == DocumentExpiryStatus.EXPIRING_SOON
                }
            if (hasUrgentDoc) {
                val careIdx = members.indexOfFirst {
                    it == AutoDeckWidgetType.MAINTENANCE_REMINDERS ||
                        it == AutoDeckWidgetType.PUC_STATUS ||
                        it == AutoDeckWidgetType.INSURANCE_STATUS ||
                        it == AutoDeckWidgetType.RC_FITNESS_STATUS ||
                        it == AutoDeckWidgetType.VEHICLE_INFO
                }
                if (careIdx >= 0) {
                    return SmartStackResolution(
                        activeType = members[careIdx],
                        activeIndex = careIdx,
                        reasonLabel = "Attention Due",
                        isContextOverride = true
                    )
                }
            }
        }

        if (clean.prioritizeCalendar && calendar.hasPermission) {
            val hasImminentEvent = calendar.upcomingEvents.any { event ->
                val delta = event.startEpochMs - nowMs
                delta in -15L * 60_000L..CALENDAR_URGENT_WINDOW_MS
            }
            if (hasImminentEvent) {
                val calIdx = members.indexOf(AutoDeckWidgetType.CALENDAR)
                if (calIdx >= 0) {
                    return SmartStackResolution(
                        activeType = members[calIdx],
                        activeIndex = calIdx,
                        reasonLabel = "Up Next",
                        isContextOverride = true
                    )
                }
            }
        }

        if (clean.prioritizeConnectivity && recentConnectivityChanged) {
            val connIdx = members.indexOf(AutoDeckWidgetType.CONNECTIVITY)
            if (connIdx >= 0) {
                val statusHint = when {
                    systemStatus.isBluetoothConnected -> "BT Connected"
                    systemStatus.isWifiConnected -> "Wi-Fi Linked"
                    else -> "Connectivity"
                }
                return SmartStackResolution(
                    activeType = members[connIdx],
                    activeIndex = connIdx,
                    reasonLabel = statusHint,
                    isContextOverride = true
                )
            }
        }

        // 3. Otherwise rotate smoothly (or hold slot 0 when auto-rotation is off)
        val safeIdx = if (clean.autoRotateEnabled) {
            ((autoIndex % members.size) + members.size) % members.size
        } else {
            0
        }
        return SmartStackResolution(
            activeType = members[safeIdx],
            activeIndex = safeIdx,
            reasonLabel = if (clean.autoRotateEnabled) "Auto Stack" else "Pinned",
            isContextOverride = false
        )
    }
}
