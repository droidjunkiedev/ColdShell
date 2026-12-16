package com.droidjunkie.multitool.root

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import androidx.compose.runtime.Immutable
import com.droidjunkie.multitool.core.CrashLogger
import com.droidjunkie.multitool.core.FaultIsolatedScope
import com.topjohnwu.superuser.Shell
import com.topjohnwu.superuser.ipc.RootService
import com.topjohnwu.superuser.nio.FileSystemManager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest

/**
 * libsu RootService exposing FileSystemManager over Binder IPC for fast
 * root filesystem reads without spawning repeated subshells.
 */
class AmtRootFileService : RootService() {
    override fun onBind(intent: Intent): IBinder = FileSystemManager.getService()
}

@Immutable
data class FastRootSnapshot(
    val isRooted: Boolean = false,
    val nioServiceBound: Boolean = false,
    val slotSuffix: String = "",
    val selinuxMode: String = "Kernel Protected",
    val magiskVersion: String = "",
    val ksuVersion: String = "",
    val apatchVersion: String = "",
    val moduleCount: Int = 0
)

/**
 * High-speed root engine combining libsu:nio Binder FileSystemManager, single-pass
 * KEY=VALUE environment probing, and zero-copy FileChannel.transferTo() I/O.
 */
object FastRootEngine {
    private const val SUBSYSTEM = "FastRootEngine"

    private val _snapshot = MutableStateFlow(FastRootSnapshot())
    val snapshot: StateFlow<FastRootSnapshot> = _snapshot.asStateFlow()

    @Volatile
    private var remoteFs: FileSystemManager? = null

    @Volatile
    private var pendingBind: CompletableDeferred<FileSystemManager?>? = null

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val fs = service?.let { runCatching { FileSystemManager.getRemote(it) }.getOrNull() }
            remoteFs = fs
            _snapshot.value = _snapshot.value.copy(nioServiceBound = fs != null)
            pendingBind?.complete(fs)
            pendingBind = null
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            remoteFs = null
            _snapshot.value = _snapshot.value.copy(nioServiceBound = false)
        }
    }

    suspend fun bindNioService(context: Context): FileSystemManager? {
        remoteFs?.let { return it }
        if (!runCatching { Shell.getShell().isRoot }.getOrDefault(false)) return null

        return FaultIsolatedScope.runIsolated(SUBSYSTEM, timeoutMs = 5_000L, fallback = null) {
            val deferred = CompletableDeferred<FileSystemManager?>()
            pendingBind = deferred
            withContext(Dispatchers.Main) {
                val intent = Intent(context.applicationContext, AmtRootFileService::class.java)
                RootService.bind(intent, connection)
            }
            deferred.await()
        }
    }

    /**
     * Single-pass KEY=VALUE shell probe minimizing fork/exec overhead on startup.
     */
    suspend fun probeSinglePass(context: Context): FastRootSnapshot =
        FaultIsolatedScope.runIsolated(SUBSYSTEM, fallback = _snapshot.value) {
            val rooted = runCatching { Shell.getShell().isRoot }.getOrDefault(false)
            if (!rooted) {
                val snap = FastRootSnapshot(isRooted = false, selinuxMode = "Unrooted")
                _snapshot.value = snap
                return@runIsolated snap
            }

            val fs = bindNioService(context)
            val script = """
                echo "SLOT=$(getprop ro.boot.slot_suffix)"
                echo "SELINUX=$(getenforce 2>/dev/null || echo Protected)"
                echo "MAGISK=$(magisk -v 2>/dev/null)"
                echo "KSU=$(ksud -V 2>/dev/null)"
                echo "APATCH=$(apd -V 2>/dev/null)"
                echo "MODS=$(ls -1 /data/adb/modules 2>/dev/null | wc -l)"
            """.trimIndent()
            val kv = parseKeyValueLines(Shell.cmd(script).exec().out)

            val snap = FastRootSnapshot(
                isRooted = true,
                nioServiceBound = fs != null,
                slotSuffix = kv["SLOT"].orEmpty(),
                selinuxMode = kv["SELINUX"].orEmpty().ifBlank { "Kernel Protected" },
                magiskVersion = kv["MAGISK"].orEmpty(),
                ksuVersion = kv["KSU"].orEmpty(),
                apatchVersion = kv["APATCH"].orEmpty(),
                moduleCount = kv["MODS"]?.toIntOrNull() ?: 0
            )
            _snapshot.value = snap
            snap
        }

    suspend fun readSysfsFast(context: Context, path: String): String? =
        FaultIsolatedScope.runIsolated(SUBSYSTEM, timeoutMs = 3_000L, fallback = null) {
            val fs = remoteFs ?: bindNioService(context)
            if (fs != null) {
                val extFile = fs.getFile(path)
                if (extFile.exists() && extFile.canRead()) {
                    return@runIsolated extFile.newInputStream().bufferedReader().use { it.readText().trim() }
                }
            }
            if (runCatching { Shell.getShell().isRoot }.getOrDefault(false)) {
                Shell.cmd("cat \"$path\" 2>/dev/null").exec().out.firstOrNull()?.trim()
            } else {
                val local = File(path)
                if (local.exists() && local.canRead()) local.readText().trim() else null
            }
        }

    /**
     * Zero-copy kernel transfer via FileChannel.transferTo() for rapid local backups and staging.
     */
    suspend fun zeroCopyTransfer(source: File, destination: File): Long =
        FaultIsolatedScope.runIsolated(SUBSYSTEM, fallback = -1L) {
            destination.parentFile?.mkdirs()
            FileInputStream(source).channel.use { src ->
                FileOutputStream(destination).channel.use { dst ->
                    val total = src.size()
                    var transferred = 0L
                    while (transferred < total) {
                        val n = src.transferTo(transferred, total - transferred, dst)
                        if (n <= 0L) break
                        transferred += n
                    }
                    transferred
                }
            }
        }

    suspend fun hashFileSha256Fast(file: File): String =
        FaultIsolatedScope.runIsolated(SUBSYSTEM, fallback = "") {
            val digest = MessageDigest.getInstance("SHA-256")
            FileInputStream(file).channel.use { ch ->
                val buf = java.nio.ByteBuffer.allocateDirect(64 * 1024)
                while (ch.read(buf) > 0) {
                    buf.flip()
                    digest.update(buf)
                    buf.clear()
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        }

    internal fun parseKeyValueLines(lines: List<String>): Map<String, String> {
        val map = mutableMapOf<String, String>()
        for (raw in lines) {
            val idx = raw.indexOf('=')
            if (idx > 0) {
                map[raw.substring(0, idx).trim()] = raw.substring(idx + 1).trim()
            }
        }
        return map
    }
}
