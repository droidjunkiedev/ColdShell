package com.droidjunkie.multitool.root

import android.content.Context
import android.net.Uri
import com.droidjunkie.multitool.core.CrashLogger
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class IntegrityModulesState(
    val trickyStoreInstalled: Boolean = false,
    val playIntegrityFixInstalled: Boolean = false,
    val shamikoInstalled: Boolean = false,
    val zygiskAssistantInstalled: Boolean = false,
    val hasKeyboxXml: Boolean = false,
    val targetTxtEntries: List<String> = emptyList(),
    val systemlessHostsActive: Boolean = false,
    val whiteoutCount: Int = 0
)

data class LiveTcpSocketEntry(
    val localEndpoint: String,
    val remoteEndpoint: String,
    val stateLabel: String,
    val uid: Int
)

/**
 * Root Privacy, Integrity, Firewall, Live Socket Inspection, Systemless Hosts & Whiteout Manager.
 * Zero-panic read-only fallback on unrooted or GrapheneOS hardened kernels.
 */
object PrivacyAndIntegrityManager {
    const val TRICKY_DIR = "/data/adb/tricky_store"
    const val TRICKY_TARGET_TXT = "$TRICKY_DIR/target.txt"
    const val TRICKY_KEYBOX_XML = "$TRICKY_DIR/keybox.xml"
    const val SYSTEMLESS_HOSTS_MODULE = "/data/adb/modules/amt_hosts"
    const val WHITEOUT_MODULE = "/data/adb/modules/amt_whiteout"

    suspend fun probeIntegrityState(): IntegrityModulesState = withContext(Dispatchers.IO) {
        try {
            if (!runCatching { Shell.getShell().isRoot }.getOrDefault(false)) {
                return@withContext IntegrityModulesState()
            }
            val tricky = Shell.cmd("test -d \"$TRICKY_DIR\" || test -d /data/adb/modules/tricky_store").exec().isSuccess
            val pif = Shell.cmd("test -d /data/adb/modules/playintegrityfix || test -d /data/adb/modules/playintegrityfork").exec().isSuccess
            val shamiko = Shell.cmd("test -d /data/adb/modules/zygisk_shamiko").exec().isSuccess
            val zAssist = Shell.cmd("test -d /data/adb/modules/zygisk-assistant").exec().isSuccess
            val keybox = Shell.cmd("test -s \"$TRICKY_KEYBOX_XML\"").exec().isSuccess

            val targetLines = Shell.cmd("cat \"$TRICKY_TARGET_TXT\" 2>/dev/null").exec().out
                .map { it.trim() }
                .filter { it.isNotBlank() && !it.startsWith("#") }

            val hostsActive = Shell.cmd(
                "test -f \"$SYSTEMLESS_HOSTS_MODULE/system/etc/hosts\" && ! test -f \"$SYSTEMLESS_HOSTS_MODULE/disable\""
            ).exec().isSuccess || Shell.cmd("test -f /data/adb/modules/hosts/system/etc/hosts").exec().isSuccess

            val whiteoutCount = Shell.cmd("find \"$WHITEOUT_MODULE\" -type c 2>/dev/null | wc -l").exec().out
                .firstOrNull()?.trim()?.toIntOrNull() ?: 0

            IntegrityModulesState(
                trickyStoreInstalled = tricky,
                playIntegrityFixInstalled = pif,
                shamikoInstalled = shamiko,
                zygiskAssistantInstalled = zAssist,
                hasKeyboxXml = keybox,
                targetTxtEntries = targetLines,
                systemlessHostsActive = hostsActive,
                whiteoutCount = whiteoutCount
            )
        } catch (e: Exception) {
            CrashLogger.logError("PrivacyIntegrity", "Probe integrity state failed", e)
            IntegrityModulesState()
        }
    }

    /**
     * Writes sanitized package entries (supporting `?` leaf hack and `!` cert-gen suffixes)
     * into /data/adb/tricky_store/target.txt.
     */
    suspend fun saveTrickyTargetTxt(entries: List<String>): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!Shell.getShell().isRoot) return@runCatching false to "Root required"
            val sanitized = entries.map { it.trim() }
                .filter { it.matches(Regex("^[A-Za-z0-9._]+[?!]?$")) }
                .distinct()
            val payload = sanitized.joinToString("\n")
            val cmd = """
                mkdir -p "$TRICKY_DIR" && \
                cat <<'EOF' > "$TRICKY_TARGET_TXT"
                $payload
                EOF
                chmod 644 "$TRICKY_TARGET_TXT"
            """.trimIndent()
            val ok = Shell.cmd(cmd).exec().isSuccess
            if (ok) true to "Saved ${sanitized.size} target.txt entries"
            else false to "Failed writing target.txt"
        }.onFailure {
            CrashLogger.logError("PrivacyIntegrity", "saveTrickyTargetTxt failed", it)
        }.getOrDefault(false to "target.txt write error")
    }

    suspend fun importKeyboxXml(context: Context, uri: Uri): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        if (!runCatching { Shell.getShell().isRoot }.getOrDefault(false)) {
            return@withContext false to "Root required"
        }
        val tempFile = File(context.cacheDir, "amt_keybox_${System.currentTimeMillis()}.xml")
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output -> input.copyTo(output) }
            } ?: return@withContext false to "Unable to open selected XML"
            val content = tempFile.readText()
            if (!content.contains("<AndroidAttestation", ignoreCase = true) && !content.contains("<Keybox", ignoreCase = true)) {
                return@withContext false to "Selected XML does not look like a valid Keybox file."
            }
            val cmd = "mkdir -p \"$TRICKY_DIR\" && cp \"${tempFile.absolutePath}\" \"$TRICKY_KEYBOX_XML\" && chmod 600 \"$TRICKY_KEYBOX_XML\""
            val ok = Shell.cmd(cmd).exec().isSuccess
            if (ok) true to "Imported keybox.xml into $TRICKY_KEYBOX_XML"
            else false to "Failed installing keybox.xml"
        } catch (e: Exception) {
            CrashLogger.logError("PrivacyIntegrity", "importKeyboxXml failed", e)
            false to (e.message ?: "Keybox import failed")
        } finally {
            runCatching { tempFile.delete() }
        }
    }

    /**
     * Applies per-UID iptables / ip6tables firewall rules blocking Wi-Fi (`wlan+`) and/or
     * Cellular (`rmnet+`, `ccmni+`) outbound packets for the selected app UID.
     */
    suspend fun setUidFirewallRule(
        uid: Int,
        blockWifi: Boolean,
        blockCellular: Boolean
    ): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        if (uid < 10000) return@withContext false to "Refusing to firewall core system UID < 10000"
        runCatching {
            if (!Shell.getShell().isRoot) return@runCatching false to "Root required for iptables firewall"
            val cmds = mutableListOf(
                "iptables -D OUTPUT -m owner --uid-owner $uid -o wlan+ -j REJECT 2>/dev/null || true",
                "iptables -D OUTPUT -m owner --uid-owner $uid -o rmnet+ -j REJECT 2>/dev/null || true",
                "ip6tables -D OUTPUT -m owner --uid-owner $uid -o wlan+ -j REJECT 2>/dev/null || true",
                "ip6tables -D OUTPUT -m owner --uid-owner $uid -o rmnet+ -j REJECT 2>/dev/null || true"
            )
            if (blockWifi) {
                cmds += "iptables -I OUTPUT -m owner --uid-owner $uid -o wlan+ -j REJECT"
                cmds += "ip6tables -I OUTPUT -m owner --uid-owner $uid -o wlan+ -j REJECT"
            }
            if (blockCellular) {
                cmds += "iptables -I OUTPUT -m owner --uid-owner $uid -o rmnet+ -j REJECT"
                cmds += "ip6tables -I OUTPUT -m owner --uid-owner $uid -o rmnet+ -j REJECT"
            }
            val ok = Shell.cmd(*cmds.toTypedArray()).exec().isSuccess
            if (ok) true to "Updated firewall rules for UID $uid (Wi-Fi=${if (blockWifi) "BLOCK" else "ALLOW"}, Cell=${if (blockCellular) "BLOCK" else "ALLOW"})"
            else false to "iptables rule update failed"
        }.onFailure {
            CrashLogger.logError("PrivacyIntegrity", "iptables firewall rule failed for UID $uid", it)
        }.getOrDefault(false to "Firewall update error")
    }

    /**
     * Inspects live IPv4 TCP sockets from /proc/net/tcp (root or fallback) without crashing.
     */
    suspend fun readLiveTcpSockets(limit: Int = 30): List<LiveTcpSocketEntry> = withContext(Dispatchers.IO) {
        runCatching {
            val lines = if (runCatching { Shell.getShell().isRoot }.getOrDefault(false)) {
                Shell.cmd("cat /proc/net/tcp 2>/dev/null").exec().out
            } else {
                val f = File("/proc/net/tcp")
                if (f.exists() && f.canRead()) f.readLines() else emptyList()
            }
            parseProcNetTcp(lines).take(limit)
        }.onFailure {
            CrashLogger.logError("PrivacyIntegrity", "Failed reading /proc/net/tcp", it)
        }.getOrDefault(emptyList())
    }

    /**
     * Toggles a built-in systemless /etc/hosts ad/tracker blocking module via Magic Mount.
     */
    suspend fun setSystemlessHostsEnabled(enabled: Boolean): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!Shell.getShell().isRoot) return@runCatching false to "Root required"
            if (!enabled) {
                val ok = Shell.cmd("touch \"$SYSTEMLESS_HOSTS_MODULE/disable\" 2>/dev/null || rm -rf \"$SYSTEMLESS_HOSTS_MODULE\"").exec().isSuccess
                return@runCatching ok to if (ok) "Systemless hosts disabled (reboot to apply)" else "Disable failed"
            }
            val hostsTemplate = """
                127.0.0.1 localhost
                ::1 ip6-localhost
                # ColdShell Offline Telemetry & Ad Blocker
                0.0.0.0 doubleclick.net
                0.0.0.0 adservice.google.com
                0.0.0.0 pagead2.googlesyndication.com
                0.0.0.0 app-measurement.com
                0.0.0.0 graph.facebook.com
                0.0.0.0 analytics.tiktok.com
                0.0.0.0 telemetry.sdk.qcloud.com
            """.trimIndent()
            val moduleProp = """
                id=amt_hosts
                name=AMT Systemless Hosts
                version=1.0
                versionCode=1
                author=ColdShell
                description=Offline systemless /etc/hosts telemetry and ad blocker
            """.trimIndent()
            val cmd = """
                mkdir -p "$SYSTEMLESS_HOSTS_MODULE/system/etc" && \
                rm -f "$SYSTEMLESS_HOSTS_MODULE/disable" && \
                cat <<'EOF' > "$SYSTEMLESS_HOSTS_MODULE/module.prop"
                $moduleProp
                EOF
                cat <<'EOF' > "$SYSTEMLESS_HOSTS_MODULE/system/etc/hosts"
                $hostsTemplate
                EOF
                chmod 644 "$SYSTEMLESS_HOSTS_MODULE/system/etc/hosts"
            """.trimIndent()
            val ok = Shell.cmd(cmd).exec().isSuccess
            if (ok) true to "Systemless hosts module enabled (reboot to mount)"
            else false to "Failed configuring systemless hosts"
        }.onFailure {
            CrashLogger.logError("PrivacyIntegrity", "Systemless hosts toggle failed", it)
        }.getOrDefault(false to "Systemless hosts failed")
    }

    /**
     * Systemless Magic Mount whiteout debloat: creates a 0:0 char device at the matching
     * `/data/adb/modules/amt_whiteout/<apkParentDir>` path without modifying `/system`.
     */
    suspend fun whiteoutSystemAppPath(systemApkPath: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val clean = systemApkPath.trim()
        if (!clean.startsWith("/system/") && !clean.startsWith("/product/") && !clean.startsWith("/system_ext/")) {
            return@withContext false to "Only /system, /product, or /system_ext paths can be whiteout-masked."
        }
        if (clean.contains("..") || !clean.matches(Regex("^/[A-Za-z0-9._/-]+$"))) {
            return@withContext false to "Invalid path format"
        }
        runCatching {
            if (!Shell.getShell().isRoot) return@runCatching false to "Root required"
            val targetRel = if (clean.startsWith("/system/")) clean else "/system$clean"
            val fullWhiteout = "$WHITEOUT_MODULE$targetRel"
            val parentDir = fullWhiteout.substringBeforeLast('/')
            val prop = """
                id=amt_whiteout
                name=AMT Systemless Debloat Whiteout
                version=1.0
                versionCode=1
                author=ColdShell
                description=OverlayFS whiteout masks for systemless app debloating
            """.trimIndent()
            val cmd = """
                mkdir -p "$parentDir" && \
                cat <<'EOF' > "$WHITEOUT_MODULE/module.prop"
                $prop
                EOF
                rm -rf "$fullWhiteout" && mknod "$fullWhiteout" c 0 0
            """.trimIndent()
            val ok = Shell.cmd(cmd).exec().isSuccess
            if (ok) true to "Created whiteout mask for $clean (reboot to apply)"
            else false to "Failed creating OverlayFS whiteout node"
        }.onFailure {
            CrashLogger.logError("PrivacyIntegrity", "Whiteout mask failed for $clean", it)
        }.getOrDefault(false to "Whiteout error")
    }

    internal fun parseProcNetTcp(lines: List<String>): List<LiveTcpSocketEntry> {
        val result = mutableListOf<LiveTcpSocketEntry>()
        for (line in lines.drop(1)) {
            val cols = line.trim().split(Regex("\\s+"))
            if (cols.size < 8) continue
            val local = decodeHexIpPort(cols[1]) ?: continue
            val remote = decodeHexIpPort(cols[2]) ?: continue
            val state = decodeTcpState(cols[3])
            val uid = cols[7].toIntOrNull() ?: -1
            result += LiveTcpSocketEntry(local, remote, state, uid)
        }
        return result
    }

    internal fun decodeHexIpPort(token: String): String? {
        val parts = token.split(':')
        if (parts.size != 2 || parts[0].length != 8) return null
        val hexIp = parts[0]
        val port = parts[1].toIntOrNull(16) ?: return null
        // /proc/net/tcp stores IPv4 in little-endian hex
        val b3 = hexIp.substring(0, 2).toIntOrNull(16) ?: return null
        val b2 = hexIp.substring(2, 4).toIntOrNull(16) ?: return null
        val b1 = hexIp.substring(4, 6).toIntOrNull(16) ?: return null
        val b0 = hexIp.substring(6, 8).toIntOrNull(16) ?: return null
        return "$b0.$b1.$b2.$b3:$port"
    }

    private fun decodeTcpState(hex: String): String = when (hex.uppercase()) {
        "01" -> "ESTABLISHED"
        "02" -> "SYN_SENT"
        "03" -> "SYN_RECV"
        "04" -> "FIN_WAIT1"
        "05" -> "FIN_WAIT2"
        "06" -> "TIME_WAIT"
        "07" -> "CLOSE"
        "08" -> "CLOSE_WAIT"
        "0A" -> "LISTEN"
        else -> "STATE_$hex"
    }
}
