package com.example.automation

import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbManager
import androidx.core.content.ContextCompat
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.TimeUnit

data class AutomationExecutionResult(
    val succeeded: Boolean,
    val message: String
)

fun interface AutomationActionExecutor {
    fun execute(rule: AutomationRule, source: String): AutomationExecutionResult
}

/**
 * Manages persistent Jetpack WorkManager scheduling for daily time-based automation rules.
 */
object SmartAutomationScheduler {

    private const val WORK_TAG_ALL = "autodeck_automation_rules"

    @Volatile
    var onWorkerCompletedCallback: (() -> Unit)? = null

    private fun uniqueWorkName(ruleId: String): String = "autodeck_automation_time_$ruleId"

    fun scheduleRule(context: Context, rule: AutomationRule) {
        val wm = runCatching { WorkManager.getInstance(context.applicationContext) }.getOrNull() ?: return
        if (!rule.isEnabled || rule.triggerType != AutomationTriggerType.SCHEDULED_TIME) {
            cancelRule(context, rule.id)
            return
        }
        val delayMs = SmartAutomationSchedulerMath.computeInitialDelayMs(
            hour = rule.scheduledHour,
            minute = rule.scheduledMinute
        )
        val input = Data.Builder()
            .putString(AutomationTimeWorker.KEY_RULE_ID, rule.id)
            .build()
        val request = OneTimeWorkRequestBuilder<AutomationTimeWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(input)
            .addTag(WORK_TAG_ALL)
            .build()
        runCatching {
            wm.enqueueUniqueWork(uniqueWorkName(rule.id), ExistingWorkPolicy.REPLACE, request)
        }
    }

    fun cancelRule(context: Context, ruleId: String) {
        val wm = runCatching { WorkManager.getInstance(context.applicationContext) }.getOrNull() ?: return
        runCatching { wm.cancelUniqueWork(uniqueWorkName(ruleId)) }
    }

    fun rescheduleAll(context: Context) {
        val store = SmartAutomationStore(context.applicationContext)
        val rules = store.loadRules()
        rules.forEach { rule ->
            if (rule.isEnabled && rule.triggerType == AutomationTriggerType.SCHEDULED_TIME) {
                scheduleRule(context, rule)
            } else {
                cancelRule(context, rule.id)
            }
        }
    }
}

/**
 * Coordinates Smart Automation Studio rule CRUD, persistent history/errors,
 * WorkManager scheduling, and live Android broadcast event listeners.
 */
class SmartAutomationCoordinator(
    private val context: Context,
    private val store: SmartAutomationStore = SmartAutomationStore(context),
    private val actionExecutor: AutomationActionExecutor? = null,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val scheduleEnabled: Boolean = true
) {

    private val appContext = context.applicationContext
    private var receiver: BroadcastReceiver? = null
    private var registered = false
    private var startupTriggered = false
    private val lastFiredAtByRuleId = mutableMapOf<String, Long>()
    private var liveExecutor: AutomationActionExecutor? = actionExecutor

    private val _uiState = MutableStateFlow(
        SmartAutomationUiState(
            rules = store.loadRules(),
            history = store.loadHistory()
        )
    )
    val uiState: StateFlow<SmartAutomationUiState> = _uiState.asStateFlow()

    fun setActionExecutor(executor: AutomationActionExecutor) {
        liveExecutor = executor
    }

    fun reloadFromStore() {
        _uiState.update {
            it.copy(
                rules = store.loadRules(),
                history = store.loadHistory()
            )
        }
    }

    fun startMonitoring() {
        if (registered) return
        registered = true
        SmartAutomationScheduler.onWorkerCompletedCallback = { reloadFromStore() }
        if (scheduleEnabled) {
            SmartAutomationScheduler.rescheduleAll(appContext)
        }
        val rx = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    BluetoothDevice.ACTION_ACL_CONNECTED ->
                        dispatchTrigger(AutomationTriggerType.BLUETOOTH_CONNECTED, "Bluetooth ACL")
                    BluetoothDevice.ACTION_ACL_DISCONNECTED ->
                        dispatchTrigger(AutomationTriggerType.BLUETOOTH_DISCONNECTED, "Bluetooth ACL")
                    Intent.ACTION_MEDIA_MOUNTED,
                    UsbManager.ACTION_USB_DEVICE_ATTACHED ->
                        dispatchTrigger(AutomationTriggerType.USB_STORAGE_ATTACHED, "USB Event")
                    Intent.ACTION_MEDIA_EJECT,
                    Intent.ACTION_MEDIA_UNMOUNTED,
                    Intent.ACTION_MEDIA_REMOVED,
                    Intent.ACTION_MEDIA_BAD_REMOVAL,
                    UsbManager.ACTION_USB_DEVICE_DETACHED ->
                        dispatchTrigger(AutomationTriggerType.USB_STORAGE_REMOVED, "USB Event")
                    Intent.ACTION_POWER_CONNECTED ->
                        dispatchTrigger(AutomationTriggerType.POWER_CONNECTED, "Power Event")
                }
            }
        }
        val btPowerFilter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
            addAction(Intent.ACTION_POWER_CONNECTED)
        }
        val mediaFilter = IntentFilter().apply {
            addAction(Intent.ACTION_MEDIA_MOUNTED)
            addAction(Intent.ACTION_MEDIA_EJECT)
            addAction(Intent.ACTION_MEDIA_UNMOUNTED)
            addAction(Intent.ACTION_MEDIA_REMOVED)
            addAction(Intent.ACTION_MEDIA_BAD_REMOVAL)
            addDataScheme("file")
        }
        runCatching {
            ContextCompat.registerReceiver(appContext, rx, btPowerFilter, ContextCompat.RECEIVER_EXPORTED)
            ContextCompat.registerReceiver(appContext, rx, mediaFilter, ContextCompat.RECEIVER_EXPORTED)
        }
        receiver = rx
    }

    fun stopMonitoring() {
        if (!registered) return
        registered = false
        SmartAutomationScheduler.onWorkerCompletedCallback = null
        receiver?.let { runCatching { appContext.unregisterReceiver(it) } }
        receiver = null
    }

    fun onAppStarted() {
        if (startupTriggered) return
        startupTriggered = true
        // Drain any UI-bound actions queued by WorkManager while AutoDeck was in the background
        val queued = store.drainPendingCommands()
        queued.forEach { cmd ->
            val tempRule = AutomationRule(
                id = cmd.ruleId,
                name = cmd.ruleName,
                actionType = cmd.actionType,
                actionParam = cmd.actionParam,
                actionMessage = cmd.actionMessage
            )
            executeAndRecord(tempRule, "WorkManager (Delivered)", updateRuleStats = false)
        }
        dispatchTrigger(AutomationTriggerType.HEAD_UNIT_START, "App Start")
    }

    fun onNetworkTransition(isOnline: Boolean) {
        if (isOnline) {
            dispatchTrigger(AutomationTriggerType.NETWORK_ONLINE, "Network Event")
        }
    }

    fun saveRule(rule: AutomationRule) {
        val clean = rule.sanitized()
        val current = store.loadRules()
        val updated = if (current.any { it.id == clean.id }) {
            current.map { if (it.id == clean.id) clean else it }
        } else {
            (listOf(clean) + current).take(SmartAutomationStore.MAX_RULES)
        }
        store.saveRules(updated)
        if (scheduleEnabled) {
            SmartAutomationScheduler.scheduleRule(appContext, clean)
        }
        _uiState.update {
            it.copy(
                rules = updated,
                lastNotice = "Saved rule \"${clean.name}\".",
                lastError = null
            )
        }
    }

    fun setRuleEnabled(ruleId: String, enabled: Boolean) {
        val current = store.loadRules()
        var target: AutomationRule? = null
        val updated = current.map { r ->
            if (r.id == ruleId) {
                r.copy(isEnabled = enabled).also { target = it }
            } else {
                r
            }
        }
        store.saveRules(updated)
        if (scheduleEnabled) {
            target?.let { SmartAutomationScheduler.scheduleRule(appContext, it) }
        }
        _uiState.update {
            it.copy(
                rules = updated,
                lastNotice = target?.let { t ->
                    if (enabled) "Enabled \"${t.name}\"." else "Disabled \"${t.name}\"."
                }
            )
        }
    }

    fun deleteRule(ruleId: String) {
        val current = store.loadRules()
        val removed = current.firstOrNull { it.id == ruleId }
        val updated = current.filterNot { it.id == ruleId }
        store.saveRules(updated)
        if (scheduleEnabled) {
            SmartAutomationScheduler.cancelRule(appContext, ruleId)
        }
        _uiState.update {
            it.copy(
                rules = updated,
                lastNotice = removed?.let { r -> "Deleted \"${r.name}\"." }
            )
        }
    }

    fun clearHistory() {
        store.saveHistory(emptyList())
        _uiState.update {
            it.copy(
                history = emptyList(),
                lastNotice = "Automation history cleared."
            )
        }
    }

    fun testRunRule(rule: AutomationRule): AutomationExecutionResult {
        return executeAndRecord(rule, source = "Test Run", updateRuleStats = true)
    }

    fun dispatchTrigger(triggerType: AutomationTriggerType, source: String) {
        val now = clockMs()
        val matching = store.loadRules().filter { it.isEnabled && it.triggerType == triggerType }
        matching.forEach { rule ->
            val prevFired = lastFiredAtByRuleId[rule.id] ?: 0L
            if (now - prevFired < TRIGGER_COOLDOWN_MS) return@forEach
            lastFiredAtByRuleId[rule.id] = now
            executeAndRecord(rule, source = source, updateRuleStats = true)
        }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(lastNotice = null, lastError = null) }
    }

    private fun executeAndRecord(
        rule: AutomationRule,
        source: String,
        updateRuleStats: Boolean
    ): AutomationExecutionResult {
        val now = clockMs()
        val executor = liveExecutor
        val result = if (executor == null) {
            AutomationExecutionResult(false, "Automation executor is not attached.")
        } else {
            runCatching { executor.execute(rule, source) }.getOrElse { ex ->
                AutomationExecutionResult(false, ex.message ?: "Unexpected error running rule.")
            }
        }

        val updatedRules = if (updateRuleStats) {
            store.loadRules().map { existing ->
                if (existing.id == rule.id) {
                    existing.copy(
                        lastRunAtEpochMs = now,
                        lastRunSuccess = result.succeeded,
                        lastRunSummary = result.message,
                        runCount = existing.runCount + 1
                    )
                } else {
                    existing
                }
            }.also { store.saveRules(it) }
        } else {
            store.loadRules()
        }

        val entry = AutomationHistoryEntry(
            ruleId = rule.id,
            ruleName = rule.name,
            triggerLabel = rule.triggerSummary(),
            actionLabel = rule.actionSummary(),
            timestampEpochMs = now,
            succeeded = result.succeeded,
            message = result.message,
            source = source
        )
        val updatedHistory = store.appendHistory(entry)

        _uiState.update {
            it.copy(
                rules = updatedRules,
                history = updatedHistory,
                lastNotice = if (result.succeeded) "${rule.name}: ${result.message}" else null,
                lastError = if (!result.succeeded) "${rule.name}: ${result.message}" else null
            )
        }
        return result
    }

    companion object {
        const val TRIGGER_COOLDOWN_MS = 5_000L
    }
}
