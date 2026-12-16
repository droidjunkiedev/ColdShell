package com.droidjunkie.multitool.core

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ShellResult(
    val exitCode: Int,
    val stdout: String,
    val stderr: String
) {
    val isSuccess: Boolean get() = exitCode == 0
    val combinedOutput: String get() = listOf(stdout, stderr).filter { it.isNotBlank() }.joinToString("\n")
}

data class RootStatus(
    val isRooted: Boolean,
    val managerName: String,
    val suVersion: String,
    val selinuxMode: String
)

object RootShell {
    fun partitionBackupsDir(context: Context): File = File(context.filesDir, "backups/partitions")

    suspend fun probeRoot(): RootStatus = withContext(Dispatchers.IO) {
        val idRes = exec("id")
        if (!idRes.isSuccess || !idRes.stdout.contains("uid=0")) {
            return@withContext RootStatus(
                isRooted = false,
                managerName = "Unrooted",
                suVersion = "None",
                selinuxMode = "Read-Only"
            )
        }
        val verRes = exec("su -v 2>/dev/null || su -V 2>/dev/null")
        val rawVer = verRes.stdout.trim()
        val manager = when {
            rawVer.contains("KernelSU", ignoreCase = true) || exec("ksud -V 2>/dev/null").isSuccess -> "KernelSU"
            rawVer.contains("APatch", ignoreCase = true) || File("/data/adb/apd").exists() -> "APatch"
            rawVer.contains("MAGISK", ignoreCase = true) || exec("magisk -v 2>/dev/null").isSuccess -> "Magisk"
            else -> "Root (su)"
        }
        val selinux = exec("getenforce").stdout.trim().ifBlank { "Unknown" }
        RootStatus(
            isRooted = true,
            managerName = manager,
            suVersion = rawVer.ifBlank { "Detected" },
            selinuxMode = selinux
        )
    }

    suspend fun exec(command: String): ShellResult = withContext(Dispatchers.IO) {
        try {
            val process = ProcessBuilder("su", "-c", command).start()
            val stdout = process.inputStream.bufferedReader().use { it.readText().trim() }
            val stderr = process.errorStream.bufferedReader().use { it.readText().trim() }
            val code = process.waitFor()
            ShellResult(code, stdout, stderr)
        } catch (e: Exception) {
            ShellResult(-1, "", e.message ?: "su execution failed")
        }
    }

    suspend fun execStreaming(
        command: String,
        onLine: (String) -> Unit
    ): Int = withContext(Dispatchers.IO) {
        try {
            val process = ProcessBuilder("su", "-c", command)
                .redirectErrorStream(true)
                .start()
            BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                var line = reader.readLine()
                while (line != null) {
                    onLine(line)
                    line = reader.readLine()
                }
            }
            process.waitFor()
        } catch (e: Exception) {
            CrashLogger.logError("RootShell", "Streaming root command failed", e)
            onLine("ERROR: ${e.message}")
            -1
        }
    }

    /**
     * Automatically backs up the active boot/init_boot partition to filesDir/backups/partitions/
     * before any flash operation.
     */
    suspend fun backupActiveBootPartition(
        context: Context,
        partitionName: String,
        slotSuffix: String,
        onLog: (String) -> Unit = {}
    ): File? = withContext(Dispatchers.IO) {
        val backupDir = partitionBackupsDir(context).apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val targetPartition = "$partitionName$slotSuffix"
        val outFile = File(backupDir, "${targetPartition}_backup_$stamp.img")
        val blockPath = "/dev/block/by-name/$targetPartition"

        onLog("Backing up $blockPath -> ${outFile.name}...")
        val code = execStreaming("dd if=$blockPath of=${outFile.absolutePath} bs=4096 2>&1", onLog)
        if (code == 0 && outFile.exists() && outFile.length() > 0L) {
            onLog("Backup verified (${StorageManager.formatBytes(outFile.length())})")
            outFile
        } else {
            outFile.delete()
            onLog("Backup failed (exit $code)")
            null
        }
    }

    suspend fun flashPartitionImage(
        context: Context,
        partitionName: String,
        slotSuffix: String,
        imagePath: String,
        onLog: (String) -> Unit
    ): Boolean {
        val backup = backupActiveBootPartition(context, partitionName, slotSuffix, onLog)
        if (backup == null) {
            onLog("ABORTED: Refusing to flash without verified partition backup.")
            return false
        }
        val blockPath = "/dev/block/by-name/$partitionName$slotSuffix"
        onLog("Flashing $imagePath -> $blockPath...")
        val code = execStreaming("dd if=\"$imagePath\" of=$blockPath bs=4096 && sync", onLog)
        onLog(if (code == 0) "Flash completed cleanly." else "Flash failed (exit $code).")
        return code == 0
    }

    suspend fun flashAnyKernelZip(
        context: Context,
        partitionName: String,
        slotSuffix: String,
        zipPath: String,
        onLog: (String) -> Unit
    ): Boolean {
        val backup = backupActiveBootPartition(context, partitionName, slotSuffix, onLog)
        if (backup == null) {
            onLog("ABORTED: Refusing to flash AnyKernel3 zip without verified backup.")
            return false
        }
        val workDir = "/data/local/tmp/dj_ak3"
        val cmd = """
            rm -rf $workDir && mkdir -p $workDir &&
            unzip -o "$zipPath" -d $workDir &&
            if [ -f $workDir/META-INF/com/google/android/update-binary ]; then
              sh $workDir/META-INF/com/google/android/update-binary 3 1 "$zipPath";
            else
              echo "Not a valid AnyKernel3 zip (missing update-binary)"; exit 2;
            fi
        """.trimIndent()
        val code = execStreaming(cmd, onLog)
        exec("rm -rf $workDir")
        onLog(if (code == 0) "AnyKernel3 flash complete." else "AnyKernel3 flash exited with $code.")
        return code == 0
    }

    suspend fun readHostsFile(): String = exec("cat /system/etc/hosts").stdout

    suspend fun saveHostsFileWithBackup(context: Context, newContent: String): ShellResult =
        withContext(Dispatchers.IO) {
            val backupDir = File(context.filesDir, "backups").apply { mkdirs() }
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val backupFile = File(backupDir, "hosts_backup_$stamp.txt")
            val current = readHostsFile()
            if (current.isNotBlank()) backupFile.writeText(current)

            val tmpFile = File(context.cacheDir, "hosts_staged.txt").apply { writeText(newContent) }
            val res = exec(
                "mount -o rw,remount /system 2>/dev/null; cp \"${tmpFile.absolutePath}\" /system/etc/hosts && chmod 644 /system/etc/hosts"
            )
            tmpFile.delete()
            res
        }

    suspend fun applyBootTunables(
        policies: List<String>,
        blockDevice: String,
        governor: String,
        ioScheduler: String,
        tcpCongestion: String,
        swappiness: Int
    ) {
        if (governor.isNotBlank()) {
            policies.forEach { policy ->
                exec("echo $governor > /sys/devices/system/cpu/cpufreq/$policy/scaling_governor")
            }
        }
        if (ioScheduler.isNotBlank() && blockDevice.isNotBlank()) {
            exec("echo $ioScheduler > /sys/block/$blockDevice/queue/scheduler")
        }
        if (tcpCongestion.isNotBlank()) {
            exec("sysctl -w net.ipv4.tcp_congestion_control=$tcpCongestion")
        }
        if (swappiness in 0..200) {
            exec("sysctl -w vm.swappiness=$swappiness")
        }
    }
}
