package com.droidjunkie.multitool.core

import androidx.compose.runtime.Immutable

enum class RiskLevel(val label: String) {
    SAFE("Safe"),
    CAUTION("Caution"),
    CRITICAL("Critical"),
    PROTECTED("Protected")
}

@Immutable
data class SystemActionRisk(
    val level: RiskLevel,
    val title: String,
    val summary: String,
    val sideEffects: String,
    val recoveryHint: String
)

/**
 * App-wide 3-Tier Risk & Warning classifier (SAFE, CAUTION, CRITICAL) enforced across
 * Debloater, OEM Profiles, Hidden Settings, Display/DPI, Automation, Firewall, and Root Workbench.
 */
object SystemRiskGuard {
    private val CRITICAL_EXACT_PACKAGES = setOf(
        "android",
        "com.android.systemui",
        "com.android.gms",
        "com.google.android.gms",
        "com.android.vending",
        "com.android.phone",
        "com.android.settings",
        "com.android.shell"
    )

    private val CRITICAL_PREFIXES = listOf(
        "com.android.providers."
    )

    private val CAUTION_PACKAGES = setOf(
        "com.google.android.aicore",
        "com.google.android.as",
        "com.samsung.android.game.gos",
        "com.sec.android.diagmonagent",
        "com.samsung.android.rubin.app",
        "com.oplus.statistics.rom",
        "com.heytap.cloud",
        "com.oplus.logkit"
    )

    private val PROTECTED_IMMUTABLE_PACKAGES = setOf(
        "android",
        "com.android.systemui",
        "com.android.settings",
        "com.android.shell"
    )

    fun assessPackageAction(packageName: String): SystemActionRisk {
        val pkg = packageName.trim()
        if (pkg in PROTECTED_IMMUTABLE_PACKAGES) {
            return SystemActionRisk(
                level = RiskLevel.PROTECTED,
                title = "Protected Core Android Package",
                summary = "$pkg is required for Android to boot and render UI. Modification is blocked by default to prevent a guaranteed bootloop.",
                sideEffects = "Immediate SystemUI or kernel framework failure preventing normal boot.",
                recoveryHint = "Keep enabled. If altered via external ADB, recover via `adb shell cmd package install-existing $pkg`."
            )
        }

        val isCritical = pkg in CRITICAL_EXACT_PACKAGES ||
            CRITICAL_PREFIXES.any { pkg.startsWith(it) }

        if (isCritical) {
            return SystemActionRisk(
                level = RiskLevel.CRITICAL,
                title = "Critical Core Framework Package",
                summary = "Removing or disabling $pkg can trigger bootloops, missing UI, broken telephony, or unrecoverable Settings crashes.",
                sideEffects = "SystemUI crash, Play Services / Account failure, or inability to boot to launcher.",
                recoveryHint = "Restore via ADB: `adb shell cmd package install-existing $pkg` or factory reset from Recovery."
            )
        }

        if (pkg in CAUTION_PACKAGES) {
            val detail = when (pkg) {
                "com.google.android.aicore", "com.google.android.as" ->
                    "Pauses on-device AI inference, Now Playing, Live Caption, and Smart Reply until re-enabled."
                "com.samsung.android.game.gos", "com.sec.android.diagmonagent", "com.samsung.android.rubin.app" ->
                    "Disables Samsung thermal/game optimization hooks or customization telemetry."
                else ->
                    "Disables OEM cloud/telemetry hooks; some vendor companion widgets may stop updating."
            }
            return SystemActionRisk(
                level = RiskLevel.CAUTION,
                title = "High-Impact System Component",
                summary = "Modifying $pkg is reversible but affects vendor system features.",
                sideEffects = detail,
                recoveryHint = "Restore anytime from Removed Apps Vault (`cmd package install-existing $pkg`)."
            )
        }

        return SystemActionRisk(
            level = RiskLevel.SAFE,
            title = "Reversible User-Facing Package",
            summary = "Removing $pkg for user 0 is reversible and does not affect Android boot stability.",
            sideEffects = "App icon and background services are removed for user 0 only.",
            recoveryHint = "Undo immediately or restore from Removed Apps Vault."
        )
    }

    fun assessDisplayOverride(): SystemActionRisk = SystemActionRisk(
        level = RiskLevel.CAUTION,
        title = "Display Resolution / DPI Override",
        summary = "An extreme wm size or wm density value can make UI buttons unreachable.",
        sideEffects = "A 15-second auto-revert countdown will automatically run `wm size reset` / `wm density reset` if you do not confirm.",
        recoveryHint = "Wait 15 seconds for automatic rollback, or run `adb shell wm size reset && adb shell wm density reset`."
    )

    fun assessPartitionFlash(targetBlock: String): SystemActionRisk = SystemActionRisk(
        level = RiskLevel.CRITICAL,
        title = "Direct Block Partition Flash",
        summary = "Writing raw bytes to /dev/block/by-name/$targetBlock directly modifies boot firmware.",
        sideEffects = "Flashing a mismatched image or wrong slot can cause an immediate bootloop or soft brick.",
        recoveryHint = "Always dump a stock partition backup first; recover via `fastboot flash $targetBlock stock.img`."
    )

    fun assessResetPropOrFirewall(actionTitle: String): SystemActionRisk = SystemActionRisk(
        level = RiskLevel.CAUTION,
        title = actionTitle,
        summary = "Applies runtime kernel/property changes that alter network routing or modem flags.",
        sideEffects = "Misconfigured rules may temporarily block app connectivity until cleared or rebooted.",
        recoveryHint = "Toggle rules off or reboot to restore stock volatile properties."
    )
}
