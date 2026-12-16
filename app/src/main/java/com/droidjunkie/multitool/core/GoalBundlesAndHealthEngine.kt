package com.droidjunkie.multitool.core

import android.app.ActivityManager
import android.content.Context
import androidx.compose.runtime.Immutable
import com.droidjunkie.multitool.adb.LocalAdbState
import com.droidjunkie.multitool.data.ToolDestination
import com.droidjunkie.multitool.shell.UnifiedShellRouter
import java.util.Locale

@Immutable
data class ProactiveHealthItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val actionLabel: String,
    val severity: RiskLevel
)

@Immutable
data class GoalBundleStep(
    val description: String,
    val shellCommand: String,
    val undoCommand: String
)

@Immutable
data class GoalBundle(
    val id: String,
    val title: String,
    val outcomeSubtitle: String,
    val riskLevel: RiskLevel,
    val steps: List<GoalBundleStep>
)

@Immutable
data class BundleExecutionReport(
    val bundleId: String,
    val bundleTitle: String,
    val succeededSteps: Int,
    val totalSteps: Int,
    val impactPill: String,
    val consoleLines: List<String>
)

@Immutable
data class NaturalIntentHit(
    val id: String,
    val title: String,
    val subtitle: String,
    val destination: ToolDestination,
    val keywords: List<String>
)

/**
 * Proactive device health scanner, reversible Goal Bundles with Dry-Run Preview & Before/After
 * impact metrics, natural-language intent search, and Promotional Showcase privacy masker.
 */
object GoalBundlesAndHealthEngine {

    val goalBundles: List<GoalBundle> = listOf(
        GoalBundle(
            id = "snappy_stock_setup",
            title = "Snappy Stock Setup",
            outcomeSubtitle = "0.75x tactile animations + peak refresh lock + flash TRIM",
            riskLevel = RiskLevel.SAFE,
            steps = listOf(
                GoalBundleStep(
                    description = "Set Window / Transition / Animator scales to 0.75x",
                    shellCommand = "settings put global window_animation_scale 0.75 && settings put global transition_animation_scale 0.75 && settings put global animator_duration_scale 0.75",
                    undoCommand = "settings put global window_animation_scale 1.00 && settings put global transition_animation_scale 1.00 && settings put global animator_duration_scale 1.00"
                ),
                GoalBundleStep(
                    description = "Lock peak display refresh rate",
                    shellCommand = "settings put system peak_refresh_rate 120.0",
                    undoCommand = "settings delete system peak_refresh_rate"
                ),
                GoalBundleStep(
                    description = "Run flash storage TRIM maintenance",
                    shellCommand = "sm fstrim",
                    undoCommand = "true"
                )
            )
        ),
        GoalBundle(
            id = "max_battery_saver",
            title = "Max Battery Saver",
            outcomeSubtitle = "60Hz efficiency lock + reduced animation overhead + low-power hint",
            riskLevel = RiskLevel.SAFE,
            steps = listOf(
                GoalBundleStep(
                    description = "Switch refresh rate cap to 60Hz for battery longevity",
                    shellCommand = "settings put system min_refresh_rate 60.0 && settings put system peak_refresh_rate 60.0",
                    undoCommand = "settings delete system min_refresh_rate && settings delete system peak_refresh_rate"
                ),
                GoalBundleStep(
                    description = "Set animations to 0.50x to minimize GPU wake frames",
                    shellCommand = "settings put global window_animation_scale 0.50 && settings put global transition_animation_scale 0.50 && settings put global animator_duration_scale 0.50",
                    undoCommand = "settings put global window_animation_scale 1.00 && settings put global transition_animation_scale 1.00 && settings put global animator_duration_scale 1.00"
                )
            )
        )
    )

    private val naturalIntents: List<NaturalIntentHit> = listOf(
        NaturalIntentHit(
            id = "intent_battery_drain",
            title = "Stop Battery Drain & Background Wakelocks",
            subtitle = "Revoke RUN_ANY_IN_BACKGROUND / WAKE_LOCK & set Standby buckets",
            destination = ToolDestination.NON_ROOT_WORKBENCH,
            keywords = listOf("stop battery drain", "battery drain", "wakelock", "standby", "background", "appops", "save battery")
        ),
        NaturalIntentHit(
            id = "intent_faster_anim",
            title = "Faster 0.75x / 0.5x Animations & Smooth Hz",
            subtitle = "Instant UI speed sliders in Non-Root Workbench",
            destination = ToolDestination.NON_ROOT_WORKBENCH,
            keywords = listOf("faster animations", "speed up", "0.75x", "snappy", "lag", "animations", "refresh rate", "120hz")
        ),
        NaturalIntentHit(
            id = "intent_remove_bloat",
            title = "Remove Bloatware Safely (With Snapshot Rollback)",
            subtitle = "OEM-gated debloat profiles & Removed Apps Vault",
            destination = ToolDestination.NON_ROOT_WORKBENCH,
            keywords = listOf("remove bloat", "debloat", "uninstall youtube", "aicore", "bixby", "bloatware", "disable app")
        ),
        NaturalIntentHit(
            id = "intent_clean_cache",
            title = "Clean Orphaned Cache & Inspect Storage",
            subtitle = "Purge temp cache, scan .thumbnails/OBB, and run fstrim",
            destination = ToolDestination.SYSTEM_FILES,
            keywords = listOf("clean cache", "free space", "storage full", "fstrim", "thumbnails", "obb", "file explorer")
        ),
        NaturalIntentHit(
            id = "intent_usb_rescue",
            title = "Rescue Another Phone Over USB-C OTG",
            subtitle = "Push APKs, run ADB debloat, or send Fastboot commands phone-to-phone",
            destination = ToolDestination.USB_OTG_RESCUE,
            keywords = listOf("usb rescue", "fastboot", "otg", "second phone", "phone to phone", "sideload")
        ),
        NaturalIntentHit(
            id = "intent_profiles_docs",
            title = "Share .amtprofile Packs & Tweak Encyclopedia",
            subtitle = "Export/import setup JSON packs or look up sysfs, AppOps & governors",
            destination = ToolDestination.PROFILES_ENCYCLOPEDIA,
            keywords = listOf("amtprofile", "encyclopedia", "sysfs", "governor", "schedutil", "what is", "profile pack")
        ),
        NaturalIntentHit(
            id = "intent_private_dns",
            title = "Switch Private DNS (Cloudflare / Quad9 / Mullvad / AdGuard)",
            subtitle = "One-tap DoT/DoH hostname toggle & background scan controls",
            destination = ToolDestination.NON_ROOT_WORKBENCH,
            keywords = listOf("dns", "private dns", "cloudflare", "quad9", "mullvad", "adguard", "dot", "doh")
        ),
        NaturalIntentHit(
            id = "intent_youtube_debloat",
            title = "Disable or Uninstall YouTube & OEM Bloatware",
            subtitle = "Reversible user-0 removal with snapshot rollback in Non-Root Workbench",
            destination = ToolDestination.NON_ROOT_WORKBENCH,
            keywords = listOf("youtube", "com.google.android.youtube", "debloat", "bloat", "aicore", "bixby", "suspend")
        ),
        NaturalIntentHit(
            id = "intent_strip_exif",
            title = "Strip Photo EXIF / GPS & Redact Privately",
            subtitle = "Clean camera metadata or blur sensitive regions before sharing",
            destination = ToolDestination.MEDIA_SCRUBBER,
            keywords = listOf("exif", "strip exif", "remove gps", "photo metadata", "blur", "redact", "scrub")
        ),
        NaturalIntentHit(
            id = "intent_receipts_pdf",
            title = "Receipts, PDF & Local Media Viewer",
            subtitle = "Offline OCR scanner, warranty tracker, and unified PDF/media reader",
            destination = ToolDestination.RECEIPTS_DOCS,
            keywords = listOf("receipt", "pdf", "ocr", "docs", "media reader", "video", "warranty")
        ),
        NaturalIntentHit(
            id = "intent_cleanlink_qr",
            title = "CleanLink & Offline QR Generator",
            subtitle = "Strip tracking params (utm, fbclid, si) and scan/generate QR codes",
            destination = ToolDestination.CLEANLINK_QR,
            keywords = listOf("cleanlink", "url", "utm", "qr", "tracker", "link")
        ),
        NaturalIntentHit(
            id = "intent_2fa_crypto",
            title = "Offline 2FA Authenticator & Encryption",
            subtitle = "Local TOTP codes and AES/Ed25519 text encryption",
            destination = ToolDestination.PRIVACY_TEXT_LAB,
            keywords = listOf("2fa", "totp", "otp", "crypto", "encrypt", "password")
        ),
        NaturalIntentHit(
            id = "intent_root_flash",
            title = "Kernel & Module Workbench (Magisk / KernelSU)",
            subtitle = "Module manager, CPU/GPU governors, ZRAM & service.d scripts",
            destination = ToolDestination.ROOT_WORKBENCH,
            keywords = listOf("magisk", "kernelsu", "apatch", "boot.img", "init_boot", "selinux", "zygisk", "trickystore", "root", "kernel")
        )
    )

    fun searchNaturalIntents(query: String): List<NaturalIntentHit> {
        val q = query.trim().lowercase(Locale.US)
        if (q.length < 2) return emptyList()
        return naturalIntents.filter { item ->
            item.title.lowercase(Locale.US).contains(q) ||
                item.subtitle.lowercase(Locale.US).contains(q) ||
                item.keywords.any { kw -> kw.contains(q) || q.contains(kw) }
        }.take(5)
    }

    /**
     * Sub-second local proactive health check returning at most 2 actionable recommendations.
     */
    fun evaluateProactiveHealth(
        context: Context,
        cacheBytes: Long,
        batteryPercent: Int,
        isCharging: Boolean,
        adbState: LocalAdbState
    ): List<ProactiveHealthItem> {
        val items = mutableListOf<ProactiveHealthItem>()

        if (cacheBytes >= 5L * 1024L * 1024L) {
            items += ProactiveHealthItem(
                id = "health_cache",
                title = "Temp Cache Ready to Clean",
                subtitle = "${StorageManager.formatBytes(cacheBytes)} of local scratch renders & staging files can be freed.",
                actionLabel = "Clean Cache",
                severity = RiskLevel.SAFE
            )
        }

        if (adbState.isPaired && !adbState.isConnected) {
            items += ProactiveHealthItem(
                id = "health_wireless_adb",
                title = "Wireless ADB Ready to Reconnect",
                subtitle = "Reconnect Built-In Wireless ADB (127.0.0.1) for instant UID 2000 tweaks & debloating.",
                actionLabel = "Reconnect",
                severity = RiskLevel.CAUTION
            )
        }

        if (isCharging && batteryPercent >= 80 && items.size < 2) {
            items += ProactiveHealthItem(
                id = "health_charge_limit",
                title = "Battery at $batteryPercent% While Charging",
                subtitle = "Enable an 80% Charge-Stop Guard to reduce long-term lithium-ion wear.",
                actionLabel = "Tune Limit",
                severity = RiskLevel.SAFE
            )
        }

        return items.take(2)
    }

    suspend fun applyGoalBundle(context: Context, bundle: GoalBundle): BundleExecutionReport {
        val beforeRamMb = readAvailableRamMb(context)

        val logs = mutableListOf<String>()
        var okCount = 0
        for (step in bundle.steps) {
            val res = UnifiedShellRouter.execute(context, step.shellCommand)
            logs += "> ${step.description}"
            logs += res.output
            if (res.success) okCount++
        }

        // Also perform safe local cache hygiene for tangible Before & After feedback
        val freedCache = if (bundle.id == "snappy_stock_setup") {
            StorageManager.clearTempCache(context)
        } else {
            0L
        }
        val afterRamMb = readAvailableRamMb(context)
        val ramDelta = (afterRamMb - beforeRamMb).coerceAtLeast(0L)
        val impact = buildString {
            if (freedCache > 0L) append("Freed ${StorageManager.formatBytes(freedCache)} cache")
            if (ramDelta > 8L) {
                if (isNotEmpty()) append(" • ")
                append("+${ramDelta} MB RAM headroom")
            }
            if (isEmpty()) {
                append(if (okCount > 0) "Applied $okCount/${bundle.steps.size} tweaks" else "Previewed ${bundle.steps.size} commands (Wireless ADB needed)")
            }
        }
        return BundleExecutionReport(
            bundleId = bundle.id,
            bundleTitle = bundle.title,
            succeededSteps = okCount,
            totalSteps = bundle.steps.size,
            impactPill = impact,
            consoleLines = logs
        )
    }

    suspend fun undoGoalBundle(context: Context, bundle: GoalBundle): Pair<Boolean, String> {
        var ok = 0
        for (step in bundle.steps.reversed()) {
            if (step.undoCommand == "true") continue
            val res = UnifiedShellRouter.execute(context, step.undoCommand)
            if (res.success) ok++
        }
        return (ok > 0) to if (ok > 0) "Reverted '${bundle.title}' ($ok step(s))" else "Undo commands logged (requires active shell)"
    }

    private fun readAvailableRamMb(context: Context): Long = runCatching {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return@runCatching 0L
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        info.availMem / (1024L * 1024L)
    }.getOrDefault(0L)
}

/**
 * Masks real hardware serials, Android IDs, local IPs, and MAC addresses with realistic
 * placeholder telemetry when Promotional Showcase / Demo Mode is active.
 */
object ShowcaseMasker {
    fun maskDeviceName(realName: String, showcaseActive: Boolean): String =
        if (showcaseActive) "Pixel 10 Pro (Demo)" else realName

    fun maskSerial(realSerial: String, showcaseActive: Boolean): String =
        if (showcaseActive) "AMT-DEMO-8492-X7" else realSerial

    fun maskIpAddress(realIp: String, showcaseActive: Boolean): String =
        if (showcaseActive) "192.168.10.42" else realIp

    fun maskMacAddress(realMac: String, showcaseActive: Boolean): String =
        if (showcaseActive) "02:AA:BB:CC:DD:42" else realMac
}
