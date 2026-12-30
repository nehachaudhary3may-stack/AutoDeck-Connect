package com.example

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.automation.AutomationActionType
import com.example.automation.AutomationExecutionResult
import com.example.automation.AutomationHistoryEntry
import com.example.automation.AutomationRule
import com.example.automation.AutomationTriggerType
import com.example.automation.SmartAutomationCatalog
import com.example.automation.SmartAutomationCoordinator
import com.example.automation.SmartAutomationSchedulerMath
import com.example.automation.SmartAutomationStore
import com.example.automation.SmartAutomationUiState
import com.example.system.BrightnessUiState
import com.example.system.SystemStatusState
import com.example.system.VolumeUiState
import com.example.ui.automation.SmartAutomationStudioScreen
import com.example.ui.dashboard.QuickSettingsPanelOverlay
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-mdpi")
class SmartAutomationStudioTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun storeRoundTripsRulesHistoryAndCapsEntriesAndHandlesCorruptJson() {
        val rule = AutomationRule(
            id = "r1",
            name = "Night Theme",
            isEnabled = true,
            triggerType = AutomationTriggerType.SCHEDULED_TIME,
            scheduledHour = 20,
            scheduledMinute = 15,
            actionType = AutomationActionType.APPLY_THEME,
            actionParam = AutoDeckThemeId.OBSIDIAN_COBALT.key,
            lastRunAtEpochMs = 1_700_000_000_000L,
            lastRunSuccess = true,
            lastRunSummary = "OK",
            runCount = 3
        )
        val encodedRules = SmartAutomationStore.encodeRules(listOf(rule))
        val decodedRules = SmartAutomationStore.decodeRules(encodedRules)
        assertEquals(1, decodedRules.size)
        assertEquals("r1", decodedRules[0].id)
        assertEquals(20, decodedRules[0].scheduledHour)
        assertEquals(15, decodedRules[0].scheduledMinute)
        assertEquals(3, decodedRules[0].runCount)
        assertEquals(true, decodedRules[0].lastRunSuccess)

        val history = (1..60).map { i ->
            AutomationHistoryEntry(
                id = "h$i",
                ruleId = "r1",
                ruleName = "Night Theme",
                triggerLabel = "Daily",
                actionLabel = "Theme",
                timestampEpochMs = i.toLong() * 1000L,
                succeeded = i % 2 == 0,
                message = "Run $i",
                source = "Test"
            )
        }
        val decodedHistory = SmartAutomationStore.decodeHistory(SmartAutomationStore.encodeHistory(history))
        assertEquals(SmartAutomationStore.MAX_HISTORY_ENTRIES, decodedHistory.size)

        assertTrue(SmartAutomationStore.decodeRules("{bad").isEmpty())
        assertTrue(SmartAutomationStore.decodeHistory("not-json").isEmpty())
    }

    @Test
    fun schedulerMathComputesPositiveDelayForSameDayAndNextDay() {
        val baseCal = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 10, 14, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val sameDayDelay = SmartAutomationSchedulerMath.computeInitialDelayMs(15, 30, baseCal.timeInMillis)
        assertEquals(90L * 60L * 1000L, sameDayDelay)

        val nextDayDelay = SmartAutomationSchedulerMath.computeInitialDelayMs(13, 0, baseCal.timeInMillis)
        assertEquals(23L * 60L * 60L * 1000L, nextDayDelay)
    }

    @Test
    fun coordinatorCrudDispatchCooldownAndErrorLoggingWorkPersistently() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SmartAutomationStore(context)
        store.saveRules(emptyList())
        store.saveHistory(emptyList())

        var currentTime = 10_000L
        var firedCount = 0
        val coordinator = SmartAutomationCoordinator(
            context = context,
            store = store,
            actionExecutor = { rule, _ ->
                firedCount += 1
                if (rule.actionType == AutomationActionType.SET_BRIGHTNESS) {
                    AutomationExecutionResult(false, "Missing Modify System Settings permission.")
                } else {
                    AutomationExecutionResult(true, "Executed ${rule.name}")
                }
            },
            clockMs = { currentTime },
            scheduleEnabled = false
        )

        val btRule = AutomationRule(
            id = "bt_rule",
            name = "BT Status",
            isEnabled = true,
            triggerType = AutomationTriggerType.BLUETOOTH_CONNECTED,
            actionType = AutomationActionType.SHOW_CONNECTIVITY_STATUS
        )
        val errRule = AutomationRule(
            id = "bright_rule",
            name = "USB Brightness",
            isEnabled = true,
            triggerType = AutomationTriggerType.USB_STORAGE_ATTACHED,
            actionType = AutomationActionType.SET_BRIGHTNESS,
            actionParam = "45"
        )
        coordinator.saveRule(btRule)
        coordinator.saveRule(errRule)
        assertEquals(2, coordinator.uiState.value.rules.size)

        // Dispatch triggers once; immediate repeat is suppressed by cooldown
        coordinator.dispatchTrigger(AutomationTriggerType.BLUETOOTH_CONNECTED, "Bluetooth ACL")
        coordinator.dispatchTrigger(AutomationTriggerType.BLUETOOTH_CONNECTED, "Bluetooth ACL")
        assertEquals(1, firedCount)

        // Advance past cooldown & disable rule -> must not fire
        currentTime += SmartAutomationCoordinator.TRIGGER_COOLDOWN_MS + 1_000L
        coordinator.setRuleEnabled("bt_rule", false)
        coordinator.dispatchTrigger(AutomationTriggerType.BLUETOOTH_CONNECTED, "Bluetooth ACL")
        assertEquals(1, firedCount)

        // Trigger error rule -> error is logged faithfully
        coordinator.dispatchTrigger(AutomationTriggerType.USB_STORAGE_ATTACHED, "USB Event")
        assertEquals(2, firedCount)
        assertEquals(1, coordinator.uiState.value.errorCount)
        assertFalse(coordinator.uiState.value.history.first().succeeded)
        assertTrue(coordinator.uiState.value.history.first().message.contains("permission"))

        // Delete rule & clear history persist
        coordinator.deleteRule("bt_rule")
        assertEquals(1, store.loadRules().size)
        coordinator.clearHistory()
        assertTrue(store.loadHistory().isEmpty())
    }

    @Test
    fun screenSupportsCreateEditToggleTestRunDeleteHistoryAndUnavailableTab() {
        val stateHolder = mutableStateOf(SmartAutomationUiState())
        var testedRuleId: String? = null

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                SmartAutomationStudioScreen(
                    uiState = stateHolder.value,
                    onSaveRule = { rule ->
                        val updated = if (stateHolder.value.rules.any { it.id == rule.id }) {
                            stateHolder.value.rules.map { if (it.id == rule.id) rule else it }
                        } else {
                            listOf(rule) + stateHolder.value.rules
                        }
                        stateHolder.value = stateHolder.value.copy(rules = updated)
                    },
                    onToggleRuleEnabled = { id, enabled ->
                        stateHolder.value = stateHolder.value.copy(
                            rules = stateHolder.value.rules.map { if (it.id == id) it.copy(isEnabled = enabled) else it }
                        )
                    },
                    onDeleteRule = { id ->
                        stateHolder.value = stateHolder.value.copy(
                            rules = stateHolder.value.rules.filterNot { it.id == id }
                        )
                    },
                    onTestRunRule = { rule ->
                        testedRuleId = rule.id
                        stateHolder.value = stateHolder.value.copy(
                            history = listOf(
                                AutomationHistoryEntry(
                                    ruleId = rule.id,
                                    ruleName = rule.name,
                                    triggerLabel = rule.triggerSummary(),
                                    actionLabel = rule.actionSummary(),
                                    timestampEpochMs = 1_700_000_000_000L,
                                    succeeded = true,
                                    message = "Test run completed",
                                    source = "Test Run"
                                )
                            )
                        )
                    },
                    onClearHistory = {
                        stateHolder.value = stateHolder.value.copy(history = emptyList())
                    },
                    onDismissBanner = {},
                    onBack = {}
                )
            }
        }

        // Honest empty states visible initially
        composeTestRule.onNodeWithTag("automation_empty_rules_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("automation_empty_history_card").assertIsDisplayed()

        // Create a new rule with validation check first
        composeTestRule.onNodeWithTag("automation_new_rule_button").performClick()
        composeTestRule.onNodeWithTag("automation_rule_editor_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("automation_rule_save_button").performClick()
        composeTestRule.onNodeWithTag("automation_rule_error_text").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("automation_rule_name_input").performTextInput("Morning USB Refresh")
        composeTestRule.onNodeWithTag("automation_trigger_usb_attached").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("automation_action_refresh_usb_media").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("automation_rule_save_button").performClick()

        assertEquals(1, stateHolder.value.rules.size)
        val createdId = stateHolder.value.rules.first().id

        // Test Run & toggle
        composeTestRule.onNodeWithTag("automation_rule_test_$createdId").performClick()
        assertEquals(createdId, testedRuleId)
        composeTestRule.onNodeWithTag("automation_history_list").assertIsDisplayed()

        composeTestRule.onNodeWithTag("automation_rule_toggle_$createdId").performClick()
        assertFalse(stateHolder.value.rules.first().isEnabled)

        // Check Unavailable Hardware Triggers tab honestly lists unsupported vehicle signals
        composeTestRule.onNodeWithTag("automation_tab_unavailable").performClick()
        composeTestRule.onNodeWithTag("automation_unavailable_triggers_pane").assertIsDisplayed()
        assertTrue(SmartAutomationCatalog.unavailableTriggers.size >= 8)

        // Delete with confirmation
        composeTestRule.onNodeWithTag("automation_rule_delete_$createdId").performClick()
        composeTestRule.onNodeWithTag("automation_delete_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("automation_delete_confirm_button").performClick()
        assertTrue(stateHolder.value.rules.isEmpty())
    }

    @Test
    fun quickSettingsShowsAutomationStudioTile() {
        var opened = false
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                QuickSettingsPanelOverlay(
                    visible = true,
                    systemStatus = SystemStatusState(),
                    volumeState = VolumeUiState(),
                    brightnessState = BrightnessUiState(percent = 70, canWriteSystemSettings = true),
                    currentThemeId = AutoDeckThemeId.OBSIDIAN_COBALT,
                    onDismiss = {},
                    onToggleDayNightTheme = {},
                    onSelectObsidianTheme = {},
                    onBrightnessChange = {},
                    onRequestWriteSettings = {},
                    onToggleWifi = {},
                    onOpenBluetooth = {},
                    onOpenHotspot = {},
                    onToggleMute = {},
                    onOpenInstalledApps = {},
                    onOpenWidgets = {},
                    onTriggerVoice = {},
                    onOpenScreensaver = {},
                    onOpenAutoDeckSettings = {},
                    onOpenAndroidSettings = {},
                    onOpenSplitScreen = {},
                    onOpenWidgetStudio = {},
                    onOpenDrivingModes = {},
                    activeDrivingModeLabel = "Normal",
                    onOpenJourneyJournal = {},
                    onOpenAmbientStudio = {},
                    onOpenUsbFileCentre = {},
                    onOpenAutomationStudio = { opened = true }
                )
            }
        }
        composeTestRule.onNodeWithTag("quick_settings_automation_studio_button")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertTrue(opened)
    }
}
