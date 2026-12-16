package com.droidjunkie.multitool.core

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import java.util.Locale

@Immutable
data class AmtProfilePack(
    val schemaVersion: Int = 1,
    val name: String,
    val author: String = "DroidJunkie User",
    val targetSkin: String = "ANY",
    val animationScale: Float = 0.75f,
    val densityDpi: Int? = null,
    val debloatPackages: List<String> = emptyList(),
    val chargeStopThresholdPct: Int = 80
)

@Immutable
data class TweakEncyclopediaEntry(
    val term: String,
    val category: String,
    val pathOrKey: String,
    val plainEnglish: String,
    val riskLevel: RiskLevel
)

/**
 * Versioned `.amtprofile` JSON pack import/export manager (pure-Kotlin serializer/parser)
 * plus a searchable offline encyclopedia explaining sysfs nodes, AppOps, and kernel governors.
 */
object ProfilePackAndEncyclopedia {

    val encyclopediaEntries: List<TweakEncyclopediaEntry> = listOf(
        TweakEncyclopediaEntry(
            term = "schedutil Governor",
            category = "Kernel Governor",
            pathOrKey = "/sys/devices/system/cpu/cpufreq/policy*/scaling_governor",
            plainEnglish = "Modern Linux scheduler-driven CPU governor that scales frequency directly from real-time task utilization for balanced responsiveness and battery life.",
            riskLevel = RiskLevel.SAFE
        ),
        TweakEncyclopediaEntry(
            term = "powersave Governor",
            category = "Kernel Governor",
            pathOrKey = "/sys/devices/system/cpu/cpufreq/policy*/scaling_governor",
            plainEnglish = "Locks a CPU cluster to its lowest frequency step. Useful for thermal throttling or overnight standby, but slows interactive UI if applied to prime cores.",
            riskLevel = RiskLevel.CAUTION
        ),
        TweakEncyclopediaEntry(
            term = "charge_stop_level / charge_control_limit",
            category = "sysfs Battery",
            pathOrKey = "/sys/devices/platform/google,charger/charge_stop_level",
            plainEnglish = "Hardware charger IC threshold (70%–100%) that halts lithium-ion charging at your chosen cap to preserve long-term battery cycle health.",
            riskLevel = RiskLevel.SAFE
        ),
        TweakEncyclopediaEntry(
            term = "input_suspend (Bypass Charging)",
            category = "sysfs Battery",
            pathOrKey = "/sys/class/power_supply/battery/input_suspend",
            plainEnglish = "Pauses battery charging while plugged in so sustained gaming or benchmarks generate less battery heat.",
            riskLevel = RiskLevel.CAUTION
        ),
        TweakEncyclopediaEntry(
            term = "RUN_ANY_IN_BACKGROUND",
            category = "AppOps",
            pathOrKey = "cmd appops set <pkg> RUN_ANY_IN_BACKGROUND ignore",
            plainEnglish = "Prevents an app from waking up or running unscheduled background jobs when you are not actively using it.",
            riskLevel = RiskLevel.SAFE
        ),
        TweakEncyclopediaEntry(
            term = "WAKE_LOCK",
            category = "AppOps",
            pathOrKey = "cmd appops set <pkg> WAKE_LOCK ignore",
            plainEnglish = "Blocks an app from holding CPU partial wake locks that prevent deep Doze sleep.",
            riskLevel = RiskLevel.CAUTION
        ),
        TweakEncyclopediaEntry(
            term = "READ_CLIPBOARD",
            category = "AppOps",
            pathOrKey = "cmd appops set <pkg> READ_CLIPBOARD ignore",
            plainEnglish = "Stops apps from silently snooping text, OTP codes, or links stored in the Android system clipboard.",
            riskLevel = RiskLevel.SAFE
        ),
        TweakEncyclopediaEntry(
            term = "ZRAM comp_algorithm (zstd / lz4)",
            category = "sysfs Memory",
            pathOrKey = "/sys/block/zram0/comp_algorithm",
            plainEnglish = "Compresses inactive RAM pages in-memory. LZ4 prioritizes ultra-fast decompression; ZSTD packs more apps into the same RAM footprint.",
            riskLevel = RiskLevel.CAUTION
        ),
        TweakEncyclopediaEntry(
            term = "TCP Congestion Control (bbr / cubic)",
            category = "Kernel Network",
            pathOrKey = "/proc/sys/net/ipv4/tcp_congestion_control",
            plainEnglish = "Controls packet pacing and throughput recovery over lossy cellular or Wi-Fi links. BBR often lowers latency under congestion.",
            riskLevel = RiskLevel.SAFE
        ),
        TweakEncyclopediaEntry(
            term = "Global Mount Namespace (mnt_ns)",
            category = "Root Daemon",
            pathOrKey = "magisk --sqlite settings.mnt_ns",
            plainEnglish = "Determines whether root mount changes made by a shell session are visible globally across apps (0) or isolated per process (1).",
            riskLevel = RiskLevel.CAUTION
        )
    )

    fun searchEncyclopedia(query: String): List<TweakEncyclopediaEntry> {
        val q = query.trim().lowercase(Locale.US)
        if (q.isBlank()) return encyclopediaEntries
        return encyclopediaEntries.filter { e ->
            e.term.lowercase(Locale.US).contains(q) ||
                e.category.lowercase(Locale.US).contains(q) ||
                e.pathOrKey.lowercase(Locale.US).contains(q) ||
                e.plainEnglish.lowercase(Locale.US).contains(q)
        }
    }

    fun buildDryRunCommands(pack: AmtProfilePack): List<String> = buildList {
        val s = String.format(Locale.US, "%.2f", pack.animationScale.coerceIn(0f, 1.5f))
        add("settings put global window_animation_scale $s")
        add("settings put global transition_animation_scale $s")
        add("settings put global animator_duration_scale $s")
        pack.densityDpi?.takeIf { it in 160..840 }?.let { dpi ->
            add("wm density $dpi")
        }
        pack.debloatPackages.forEach { pkg ->
            add("pm uninstall -k --user 0 $pkg")
        }
    }

    fun serializePack(pack: AmtProfilePack): String {
        fun esc(s: String) = s.replace("\\", "\\\\").replace("\"", "\\\"")
        val pkgsJson = pack.debloatPackages.joinToString(",") { "\"${esc(it)}\"" }
        val dpiVal = pack.densityDpi?.toString() ?: "null"
        return buildString {
            appendLine("{")
            appendLine("  \"schemaVersion\": ${pack.schemaVersion},")
            appendLine("  \"name\": \"${esc(pack.name)}\",")
            appendLine("  \"author\": \"${esc(pack.author)}\",")
            appendLine("  \"targetSkin\": \"${esc(pack.targetSkin)}\",")
            appendLine("  \"animationScale\": ${String.format(Locale.US, "%.2f", pack.animationScale)},")
            appendLine("  \"densityDpi\": $dpiVal,")
            appendLine("  \"chargeStopThresholdPct\": ${pack.chargeStopThresholdPct},")
            appendLine("  \"debloatPackages\": [$pkgsJson]")
            append("}")
        }
    }

    fun parsePack(rawJson: String): AmtProfilePack? = runCatching {
        val schema = Regex("\"schemaVersion\"\\s*:\\s*(\\d+)").find(rawJson)?.groupValues?.get(1)?.toIntOrNull() ?: 1
        val name = Regex("\"name\"\\s*:\\s*\"((?:\\\\.|[^\"])*)\"").find(rawJson)?.groupValues?.get(1)?.replace("\\\"", "\"")
            ?: return@runCatching null
        val author = Regex("\"author\"\\s*:\\s*\"((?:\\\\.|[^\"])*)\"").find(rawJson)?.groupValues?.get(1)?.replace("\\\"", "\"") ?: "Community"
        val skin = Regex("\"targetSkin\"\\s*:\\s*\"((?:\\\\.|[^\"])*)\"").find(rawJson)?.groupValues?.get(1) ?: "ANY"
        val anim = Regex("\"animationScale\"\\s*:\\s*([0-9.]+)").find(rawJson)?.groupValues?.get(1)?.toFloatOrNull() ?: 0.75f
        val dpi = Regex("\"densityDpi\"\\s*:\\s*(\\d+)").find(rawJson)?.groupValues?.get(1)?.toIntOrNull()
        val chargeStop = Regex("\"chargeStopThresholdPct\"\\s*:\\s*(\\d+)").find(rawJson)?.groupValues?.get(1)?.toIntOrNull() ?: 80
        val arrBody = Regex("\"debloatPackages\"\\s*:\\s*\\[(.*?)]", RegexOption.DOT_MATCHES_ALL)
            .find(rawJson)?.groupValues?.get(1).orEmpty()
        val pkgs = Regex("\"((?:\\\\.|[^\"])*)\"").findAll(arrBody)
            .map { it.groupValues[1].trim() }
            .filter { it.matches(Regex("^[A-Za-z0-9._]{3,128}$")) }
            .toList()

        AmtProfilePack(
            schemaVersion = schema,
            name = name,
            author = author,
            targetSkin = skin,
            animationScale = anim,
            densityDpi = dpi,
            debloatPackages = pkgs,
            chargeStopThresholdPct = chargeStop
        )
    }.getOrNull()

    fun exportPackToUri(context: Context, uri: Uri, pack: AmtProfilePack): Boolean = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(serializePack(pack).toByteArray(Charsets.UTF_8))
        } != null
    }.onFailure {
        CrashLogger.logError("ProfilePack", "Failed exporting .amtprofile", it)
    }.getOrDefault(false)

    fun importPackFromUri(context: Context, uri: Uri): AmtProfilePack? = runCatching {
        val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: return@runCatching null
        parsePack(raw)
    }.onFailure {
        CrashLogger.logError("ProfilePack", "Failed importing .amtprofile", it)
    }.getOrNull()
}
