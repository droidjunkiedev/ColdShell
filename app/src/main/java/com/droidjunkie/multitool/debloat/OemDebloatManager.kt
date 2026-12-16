package com.droidjunkie.multitool.debloat

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.runtime.Immutable
import com.droidjunkie.multitool.core.CrashLogger
import com.droidjunkie.multitool.core.DeviceSkin
import com.droidjunkie.multitool.core.FaultIsolatedScope
import com.droidjunkie.multitool.core.RiskLevel
import com.droidjunkie.multitool.shell.ShellBackend
import com.droidjunkie.multitool.shell.ShellRouteResult
import com.droidjunkie.multitool.shell.UnifiedShellRouter
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Immutable
data class DebloatPackageSpec(
    val packageName: String,
    val label: String,
    val description: String,
    val riskLevel: RiskLevel
)

@Immutable
data class OemDebloatProfile(
    val id: String,
    val targetSkin: DeviceSkin,
    val title: String,
    val subtitle: String,
    val riskLevel: RiskLevel,
    val packages: List<DebloatPackageSpec>
)

@Immutable
data class DebloatSnapshotRecord(
    val fileName: String,
    val profileTitle: String,
    val timestamp: Long,
    val packagesRemoved: List<String>,
    val packagesDisabled: List<String>
)

@Immutable
data class ExportedSystemActivity(
    val packageName: String,
    val activityName: String,
    val label: String
)

/**
 * Hardware & Skin-gated OEM Debloat Profile manager with pre-flight installed-package filtering,
 * timestamped JSON state snapshots for one-tap rollback, Removed Apps Vault tracking, and
 * Hidden System Activity discovery.
 */
object OemDebloatManager {
    private const val SUBSYSTEM = "OemDebloatManager"
    private const val SNAPSHOT_DIR = "debloat_snapshots"
    private const val PREFS_VAULT = "amt_removed_apps_vault"
    private const val KEY_REMOVED_PKGS = "removed_packages"
    private val SAFE_PKG = Regex("^[A-Za-z0-9._]{3,128}$")

    val allProfiles: List<OemDebloatProfile> = listOf(
        // Google Pixel (PIXEL_UI)
        OemDebloatProfile(
            id = "pixel_reclaimer",
            targetSkin = DeviceSkin.PIXEL_UI,
            title = "Pixel Storage & RAM Reclaimer",
            subtitle = "Reclaims multi-GB on-device AI & intelligence caches. Disabling AICore / System Intelligence pauses Live Caption, Smart Text Selection, and Now Playing until re-enabled.",
            riskLevel = RiskLevel.CAUTION,
            packages = listOf(
                DebloatPackageSpec("com.google.android.aicore", "Android AICore", "On-device Gemini Nano model runtime (~4.2 GB storage / ~900 MB RAM)", RiskLevel.CAUTION),
                DebloatPackageSpec("com.google.android.as", "Android System Intelligence", "Live Caption, Smart Text Selection & Now Playing (~350 MB RAM)", RiskLevel.CAUTION),
                DebloatPackageSpec("com.google.android.as.oss", "Private Compute Services", "Background ML compute bridge for System Intelligence", RiskLevel.CAUTION)
            )
        ),
        OemDebloatProfile(
            id = "pixel_bloat_demo",
            targetSkin = DeviceSkin.PIXEL_UI,
            title = "Pixel Bloat & Demo Strip",
            subtitle = "Reversible removal of YouTube, Pixel Tips, Retail Demo, and Feedback stubs for user 0.",
            riskLevel = RiskLevel.SAFE,
            packages = listOf(
                DebloatPackageSpec("com.google.android.youtube", "YouTube", "Preinstalled video client (reversible)", RiskLevel.SAFE),
                DebloatPackageSpec("com.google.android.apps.tips", "Pixel Tips", "Onboarding tips & feature promos", RiskLevel.SAFE),
                DebloatPackageSpec("com.google.android.retaildemo", "Retail Demo Mode", "Store display kiosk stub", RiskLevel.SAFE),
                DebloatPackageSpec("com.google.android.feedback", "Market Feedback Agent", "Telemetry feedback prompt stub", RiskLevel.SAFE)
            )
        ),

        // Samsung One UI (SAMSUNG_ONE_UI)
        OemDebloatProfile(
            id = "oneui_bloat_carrier",
            targetSkin = DeviceSkin.SAMSUNG_ONE_UI,
            title = "One UI Bloat & Carrier Strip",
            subtitle = "Removes Bixby, Samsung Free, Global Goals, AR Zone, and Meta preinstall stubs.",
            riskLevel = RiskLevel.SAFE,
            packages = listOf(
                DebloatPackageSpec("com.samsung.android.bixby.agent", "Bixby Voice", "Bixby voice assistant", RiskLevel.SAFE),
                DebloatPackageSpec("com.samsung.android.visionintelligence", "Bixby Vision", "Camera shopping/vision stub", RiskLevel.SAFE),
                DebloatPackageSpec("com.samsung.android.app.routines", "Modes & Routines", "Samsung routines engine", RiskLevel.SAFE),
                DebloatPackageSpec("com.samsung.android.app.spage", "Samsung Free", "Home feed aggregator", RiskLevel.SAFE),
                DebloatPackageSpec("com.samsung.sree", "Samsung Global Goals", "Promotional lock-screen app", RiskLevel.SAFE),
                DebloatPackageSpec("com.samsung.android.arzone", "AR Zone", "AR emoji & camera stickers", RiskLevel.SAFE),
                DebloatPackageSpec("com.facebook.system", "Meta App Installer", "Preinstalled Meta stub", RiskLevel.SAFE),
                DebloatPackageSpec("com.facebook.appmanager", "Meta App Manager", "Background Meta updater stub", RiskLevel.SAFE)
            )
        ),
        OemDebloatProfile(
            id = "oneui_telemetry_gos",
            targetSkin = DeviceSkin.SAMSUNG_ONE_UI,
            title = "One UI Telemetry & GOS Strip",
            subtitle = "Disables DiagMonAgent, Customization Service, and Game Optimizing Service.",
            riskLevel = RiskLevel.CAUTION,
            packages = listOf(
                DebloatPackageSpec("com.sec.android.diagmonagent", "DiagMonAgent", "Samsung diagnostic telemetry reporter", RiskLevel.CAUTION),
                DebloatPackageSpec("com.samsung.android.rubin.app", "Customization Service", "Behavioral personalization daemon", RiskLevel.CAUTION),
                DebloatPackageSpec("com.samsung.android.game.gos", "Game Optimizing Service", "Samsung thermal/FPS throttling daemon", RiskLevel.CAUTION)
            )
        ),

        // OnePlus OxygenOS (ONEPLUS_OXYGEN_OS)
        OemDebloatProfile(
            id = "oxygen_bloat_shelf",
            targetSkin = DeviceSkin.ONEPLUS_OXYGEN_OS,
            title = "OxygenOS Bloat & Shelf Strip",
            subtitle = "Removes OnePlus Community, Zen Space, Clone Phone, Game Center, and Meta stubs.",
            riskLevel = RiskLevel.SAFE,
            packages = listOf(
                DebloatPackageSpec("net.oneplus.forums", "OnePlus Community", "Forum & promo client", RiskLevel.SAFE),
                DebloatPackageSpec("com.oneplus.brickmode", "Zen Space", "Focus timer app", RiskLevel.SAFE),
                DebloatPackageSpec("com.oneplus.backuprestore", "Clone Phone", "Device migration tool", RiskLevel.SAFE),
                DebloatPackageSpec("com.oplus.games", "Game Center", "Oplus gaming overlay", RiskLevel.SAFE),
                DebloatPackageSpec("com.facebook.system", "Meta App Installer", "Preinstalled Meta stub", RiskLevel.SAFE),
                DebloatPackageSpec("com.facebook.appmanager", "Meta App Manager", "Background Meta updater stub", RiskLevel.SAFE)
            )
        ),
        OemDebloatProfile(
            id = "oplus_telemetry_heytap",
            targetSkin = DeviceSkin.ONEPLUS_OXYGEN_OS,
            title = "Oplus Telemetry & HeyTap Strip",
            subtitle = "Disables HeyTap Cloud, Oplus LogKit, and ROM analytics telemetry.",
            riskLevel = RiskLevel.CAUTION,
            packages = listOf(
                DebloatPackageSpec("com.heytap.cloud", "HeyTap Cloud", "Vendor cloud sync service", RiskLevel.CAUTION),
                DebloatPackageSpec("com.oplus.logkit", "Oplus LogKit", "Vendor diagnostic logger", RiskLevel.CAUTION),
                DebloatPackageSpec("com.oplus.statistics.rom", "Oplus ROM Statistics", "System telemetry uploader", RiskLevel.CAUTION)
            )
        ),

        // Stock Android / AOSP (STOCK_AOSP)
        OemDebloatProfile(
            id = "aosp_light_strip",
            targetSkin = DeviceSkin.STOCK_AOSP,
            title = "AOSP / GApps Light Strip",
            subtitle = "Reversible cleanup of YouTube, Google TV, Android Auto stub, and Print recommendations.",
            riskLevel = RiskLevel.SAFE,
            packages = listOf(
                DebloatPackageSpec("com.google.android.youtube", "YouTube", "Preinstalled video app", RiskLevel.SAFE),
                DebloatPackageSpec("com.google.android.videos", "Google TV", "Preinstalled media storefront", RiskLevel.SAFE),
                DebloatPackageSpec("com.google.android.projection.gearhead", "Android Auto", "Car projection stub", RiskLevel.SAFE),
                DebloatPackageSpec("com.google.android.printservice.recommendation", "Print Recommendations", "Background print plugin suggestion service", RiskLevel.SAFE)
            )
        )
    )

    /**
     * Strict skin gating: returns ONLY profiles matching the detected DeviceSkin.
     * GrapheneOS intentionally returns an empty list to display a clean base badge.
     */
    fun profilesForSkin(skin: DeviceSkin): List<OemDebloatProfile> {
        if (skin == DeviceSkin.GRAPHENE_OS) return emptyList()
        return allProfiles.filter { it.targetSkin == skin }
    }

    /**
     * Filters a profile to packages currently installed on the device.
     */
    fun filterInstalledPackages(context: Context, profile: OemDebloatProfile): List<DebloatPackageSpec> {
        val pm = context.packageManager
        return profile.packages.filter { spec ->
            runCatching {
                pm.getPackageInfo(spec.packageName, 0)
                true
            }.getOrDefault(false)
        }
    }

    suspend fun applyProfileSelection(
        context: Context,
        profileTitle: String,
        selectedPackages: List<String>,
        disableOnly: Boolean = false
    ): Pair<Int, String> {
        val clean = selectedPackages.map { it.trim() }.filter { SAFE_PKG.matches(it) }.distinct()
        if (clean.isEmpty()) return 0 to "No packages selected."

        // Save pre-flight JSON rollback snapshot before modifying any package
        saveSnapshot(
            context = context,
            profileTitle = profileTitle,
            removed = if (disableOnly) emptyList() else clean,
            disabled = if (disableOnly) clean else emptyList()
        )

        var okCount = 0
        var lastMsg = ""
        for (pkg in clean) {
            val cmd = if (disableOnly) "pm disable-user --user 0 $pkg" else "pm uninstall -k --user 0 $pkg"
            val res = UnifiedShellRouter.execute(context, cmd)
            lastMsg = res.output
            if (res.success) {
                okCount++
                recordRemovedInVault(context, pkg)
            }
        }
        return if (okCount > 0) {
            okCount to "Applied to $okCount/${clean.size} package(s). Rollback snapshot saved."
        } else {
            0 to lastMsg.ifBlank { "Built-In Wireless ADB or Root required to apply profile." }
        }
    }

    suspend fun uninstallSingle(context: Context, packageName: String): ShellRouteResult {
        val pkg = packageName.trim()
        if (!SAFE_PKG.matches(pkg)) {
            return ShellRouteResult(false, false, ShellBackend.UNPRIVILEGED, "", "Invalid package name")
        }
        saveSnapshot(context, "Single Uninstall: $pkg", removed = listOf(pkg), disabled = emptyList())
        val res = UnifiedShellRouter.execute(context, "pm uninstall -k --user 0 $pkg")
        if (res.success) recordRemovedInVault(context, pkg)
        return res
    }

    suspend fun disableSingle(context: Context, packageName: String): ShellRouteResult {
        val pkg = packageName.trim()
        if (!SAFE_PKG.matches(pkg)) {
            return ShellRouteResult(false, false, ShellBackend.UNPRIVILEGED, "", "Invalid package name")
        }
        saveSnapshot(context, "Single Disable: $pkg", removed = emptyList(), disabled = listOf(pkg))
        val res = UnifiedShellRouter.execute(context, "pm disable-user --user 0 $pkg")
        if (res.success) recordRemovedInVault(context, pkg)
        return res
    }

    suspend fun restoreSingle(context: Context, packageName: String): ShellRouteResult {
        val pkg = packageName.trim()
        if (!SAFE_PKG.matches(pkg)) {
            return ShellRouteResult(false, false, ShellBackend.UNPRIVILEGED, "", "Invalid package name")
        }
        val res = UnifiedShellRouter.execute(
            context,
            "cmd package install-existing $pkg && pm enable $pkg"
        )
        if (res.success) removeFromVault(context, pkg)
        return res
    }

    suspend fun revertLastSnapshot(context: Context): Pair<Boolean, String> {
        val latest = loadLatestSnapshot(context) ?: return false to "No debloat snapshot available to revert."
        var restored = 0
        for (pkg in latest.packagesRemoved) {
            val r = UnifiedShellRouter.execute(context, "cmd package install-existing $pkg")
            if (r.success) {
                restored++
                removeFromVault(context, pkg)
            }
        }
        for (pkg in latest.packagesDisabled) {
            val r = UnifiedShellRouter.execute(context, "pm enable $pkg")
            if (r.success) {
                restored++
                removeFromVault(context, pkg)
            }
        }
        val total = latest.packagesRemoved.size + latest.packagesDisabled.size
        return (restored > 0) to if (restored > 0) {
            "Reverted $restored/$total package(s) from '${latest.profileTitle}'."
        } else {
            "Built-In Wireless ADB or Root required to revert '${latest.profileTitle}'."
        }
    }

    fun listRemovedVault(context: Context): List<String> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_VAULT, Context.MODE_PRIVATE)
        return prefs.getStringSet(KEY_REMOVED_PKGS, emptySet())?.sorted().orEmpty()
    }

    fun loadLatestSnapshot(context: Context): DebloatSnapshotRecord? {
        val dir = File(context.filesDir, SNAPSHOT_DIR)
        val latest = dir.listFiles { f -> f.isFile && f.name.endsWith(".json") }
            ?.maxByOrNull { it.lastModified() } ?: return null
        return parseSnapshotJson(latest.name, latest.readText())
    }

    internal fun serializeSnapshotJson(
        profileTitle: String,
        timestamp: Long,
        removed: List<String>,
        disabled: List<String>
    ): String {
        fun esc(s: String) = s.replace("\\", "\\\\").replace("\"", "\\\"")
        fun arr(list: List<String>) = list.joinToString(",") { "\"${esc(it)}\"" }
        return buildString {
            appendLine("{")
            appendLine("  \"profileTitle\": \"${esc(profileTitle)}\",")
            appendLine("  \"timestamp\": $timestamp,")
            appendLine("  \"removed\": [${arr(removed)}],")
            appendLine("  \"disabled\": [${arr(disabled)}]")
            append("}")
        }
    }

    internal fun parseSnapshotJson(fileName: String, rawJson: String): DebloatSnapshotRecord? = runCatching {
        val title = Regex("\"profileTitle\"\\s*:\\s*\"((?:\\\\.|[^\"])*)\"")
            .find(rawJson)?.groupValues?.get(1)?.replace("\\\"", "\"") ?: "Debloat Snapshot"
        val ts = Regex("\"timestamp\"\\s*:\\s*(\\d+)").find(rawJson)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        fun parseStringArray(key: String): List<String> {
            val arrBody = Regex("\"$key\"\\s*:\\s*\\[(.*?)]", RegexOption.DOT_MATCHES_ALL)
                .find(rawJson)?.groupValues?.get(1) ?: return emptyList()
            return Regex("\"((?:\\\\.|[^\"])*)\"").findAll(arrBody)
                .map { it.groupValues[1].replace("\\\"", "\"") }
                .filter { it.isNotBlank() }
                .toList()
        }
        DebloatSnapshotRecord(
            fileName = fileName,
            profileTitle = title,
            timestamp = ts,
            packagesRemoved = parseStringArray("removed"),
            packagesDisabled = parseStringArray("disabled")
        )
    }.getOrNull()

    suspend fun scanExportedSystemActivities(context: Context, query: String = ""): List<ExportedSystemActivity> =
        FaultIsolatedScope.runIsolated(SUBSYSTEM, fallback = emptyList()) {
            val pm = context.packageManager
            val q = query.trim().lowercase(Locale.US)
            val targetPkgs = listOf("com.android.settings", "com.android.systemui", "com.android.phone")
            val results = mutableListOf<ExportedSystemActivity>()

            for (pkg in targetPkgs) {
                runCatching {
                    val info = pm.getPackageInfo(pkg, PackageManager.GET_ACTIVITIES)
                    info.activities?.forEach { act ->
                        if (act.exported) {
                            val shortLabel = act.loadLabel(pm).toString().ifBlank { act.name.substringAfterLast('.') }
                            if (q.isBlank() || shortLabel.lowercase(Locale.US).contains(q) || act.name.lowercase(Locale.US).contains(q)) {
                                results += ExportedSystemActivity(pkg, act.name, shortLabel)
                            }
                        }
                    }
                }
            }
            results.distinctBy { "${it.packageName}/${it.activityName}" }.take(60)
        }

    private fun saveSnapshot(
        context: Context,
        profileTitle: String,
        removed: List<String>,
        disabled: List<String>
    ) {
        runCatching {
            val dir = File(context.filesDir, SNAPSHOT_DIR).apply { mkdirs() }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val out = File(dir, "snapshot_$stamp.json")
            out.writeText(serializeSnapshotJson(profileTitle, System.currentTimeMillis(), removed, disabled))
        }.onFailure {
            CrashLogger.logError(SUBSYSTEM, "Failed saving debloat snapshot", it)
        }
    }

    private fun recordRemovedInVault(context: Context, pkg: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_VAULT, Context.MODE_PRIVATE)
        val set = prefs.getStringSet(KEY_REMOVED_PKGS, emptySet())?.toMutableSet() ?: mutableSetOf()
        set += pkg
        prefs.edit().putStringSet(KEY_REMOVED_PKGS, set).apply()
    }

    private fun removeFromVault(context: Context, pkg: String) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_VAULT, Context.MODE_PRIVATE)
        val set = prefs.getStringSet(KEY_REMOVED_PKGS, emptySet())?.toMutableSet() ?: mutableSetOf()
        set -= pkg
        prefs.edit().putStringSet(KEY_REMOVED_PKGS, set).apply()
    }
}
