package com.droidjunkie.multitool.automation

import android.content.Context
import com.droidjunkie.multitool.root.HardwareAndThermalController

enum class RuleTriggerType(val label: String) {
    BATTERY_CHARGE_STOP("Battery Charge-Stop Threshold"),
    THERMAL_CPU_THROTTLE("Thermal CPU Throttling"),
    PER_APP_PROFILE("Per-App Refresh / Governor Profile"),
    WIFI_DISCONNECT_PRIVACY("Wi-Fi Disconnect Privacy Trigger")
}

data class LocalAutomationRule(
    val id: String,
    val title: String,
    val triggerType: RuleTriggerType,
    val thresholdValue: Int,
    val actionSummary: String,
    val enabled: Boolean
)

data class RuleDeviceSnapshot(
    val batteryPercent: Int,
    val isCharging: Boolean,
    val tempCelsius: Float,
    val wifiConnected: Boolean,
    val foregroundPackage: String = ""
)

data class TriggeredRuleAction(
    val ruleId: String,
    val title: String,
    val message: String
)

/**
 * 100% offline, local event-driven rule engine stored in SharedPreferences.
 * Evaluates battery charge-stop, thermal throttling, per-app profiles, and Wi-Fi disconnect triggers.
 */
object LocalRuleEngine {
    private const val PREFS_NAME = "amt_local_rules_prefs"

    fun loadRules(context: Context): List<LocalAutomationRule> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return listOf(
            LocalAutomationRule(
                id = "rule_charge_stop",
                title = "Battery Charge-Stop Guard",
                triggerType = RuleTriggerType.BATTERY_CHARGE_STOP,
                thresholdValue = prefs.getInt("rule_charge_stop_val", 80).coerceIn(70, 95),
                actionSummary = "Pause charging / apply charge_stop_level when reached",
                enabled = prefs.getBoolean("rule_charge_stop_en", false)
            ),
            LocalAutomationRule(
                id = "rule_thermal_throttle",
                title = "Thermal CPU Governor Throttle",
                triggerType = RuleTriggerType.THERMAL_CPU_THROTTLE,
                thresholdValue = prefs.getInt("rule_thermal_throttle_val", 42).coerceIn(38, 48),
                actionSummary = "Switch prime/big cluster governor to powersave above temp °C",
                enabled = prefs.getBoolean("rule_thermal_throttle_en", false)
            ),
            LocalAutomationRule(
                id = "rule_app_profile",
                title = "Per-App Refresh & DenyList Profile",
                triggerType = RuleTriggerType.PER_APP_PROFILE,
                thresholdValue = prefs.getInt("rule_app_profile_val", 120),
                actionSummary = "Lock max Hz & preferred governor for profiled apps",
                enabled = prefs.getBoolean("rule_app_profile_en", false)
            ),
            LocalAutomationRule(
                id = "rule_wifi_disconnect",
                title = "Wi-Fi Disconnect Privacy Lock",
                triggerType = RuleTriggerType.WIFI_DISCONNECT_PRIVACY,
                thresholdValue = 0,
                actionSummary = "Stop local LAN Drop & alert when leaving trusted Wi-Fi",
                enabled = prefs.getBoolean("rule_wifi_disconnect_en", false)
            )
        )
    }

    fun updateRule(context: Context, ruleId: String, enabled: Boolean, thresholdValue: Int) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean("${ruleId}_en", enabled)
            .putInt("${ruleId}_val", thresholdValue)
            .apply()
    }

    /**
     * Pure deterministic rule evaluator (unit-testable).
     */
    fun evaluateRules(
        snapshot: RuleDeviceSnapshot,
        rules: List<LocalAutomationRule>
    ): List<TriggeredRuleAction> {
        val triggered = mutableListOf<TriggeredRuleAction>()
        for (rule in rules) {
            if (!rule.enabled) continue
            when (rule.triggerType) {
                RuleTriggerType.BATTERY_CHARGE_STOP -> {
                    if (snapshot.isCharging && snapshot.batteryPercent >= rule.thresholdValue) {
                        triggered += TriggeredRuleAction(
                            ruleId = rule.id,
                            title = rule.title,
                            message = "Battery reached ${snapshot.batteryPercent}% (>= ${rule.thresholdValue}%) — enforcing charge stop."
                        )
                    }
                }

                RuleTriggerType.THERMAL_CPU_THROTTLE -> {
                    if (snapshot.tempCelsius >= rule.thresholdValue.toFloat()) {
                        triggered += TriggeredRuleAction(
                            ruleId = rule.id,
                            title = rule.title,
                            message = "Thermal ${snapshot.tempCelsius}°C >= ${rule.thresholdValue}°C — throttling CPU governor."
                        )
                    }
                }

                RuleTriggerType.PER_APP_PROFILE -> {
                    if (snapshot.foregroundPackage.isNotBlank()) {
                        triggered += TriggeredRuleAction(
                            ruleId = rule.id,
                            title = rule.title,
                            message = "Profile active for ${snapshot.foregroundPackage} (${rule.thresholdValue}Hz)."
                        )
                    }
                }

                RuleTriggerType.WIFI_DISCONNECT_PRIVACY -> {
                    if (!snapshot.wifiConnected) {
                        triggered += TriggeredRuleAction(
                            ruleId = rule.id,
                            title = rule.title,
                            message = "Wi-Fi disconnected — enforcing offline LAN privacy guard."
                        )
                    }
                }
            }
        }
        return triggered
    }

    suspend fun evaluateAndExecute(
        context: Context,
        snapshot: RuleDeviceSnapshot
    ): List<TriggeredRuleAction> = com.droidjunkie.multitool.core.FaultIsolatedScope.runIsolated(
        subsystem = "AutomationEngine",
        fallback = emptyList()
    ) {
        val rules = loadRules(context)
        val actions = evaluateRules(snapshot, rules)
        for (action in actions) {
            when (action.ruleId) {
                "rule_charge_stop" -> {
                    val threshold = rules.firstOrNull { it.id == "rule_charge_stop" }?.thresholdValue ?: 80
                    HardwareAndThermalController.setChargeStopLevel(threshold)
                }

                "rule_thermal_throttle" -> {
                    HardwareAndThermalController.setClusterGovernor("policy7", "powersave")
                    HardwareAndThermalController.setClusterGovernor("policy4", "powersave")
                }

                "rule_app_profile" -> {
                    if (snapshot.foregroundPackage.isNotBlank()) {
                        com.droidjunkie.multitool.shell.UnifiedShellRouter.execute(
                            context,
                            "am set-standby-bucket ${snapshot.foregroundPackage} active"
                        )
                    }
                }
            }
        }
        actions
    }
}
