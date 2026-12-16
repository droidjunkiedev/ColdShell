package com.droidjunkie.multitool.root

import android.content.Context
import android.net.Uri
import com.droidjunkie.multitool.core.CrashLogger
import com.topjohnwu.superuser.CallbackList
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class FlashOperationResult(
    val success: Boolean,
    val summary: String,
    val outputPath: String? = null
)

/**
 * Flashing, on-device boot patching, and critical partition vault engine built on
 * libsu CallbackList<String> for real-time line-by-line stdout/stderr streaming on Dispatchers.IO.
 */
object MagiskFlasherEngine {
    private val ALLOWED_FLASH_PARTITIONS = setOf("init_boot", "boot", "vendor_boot", "dtbo")
    private val CRITICAL_VAULT_PARTITIONS = listOf("init_boot", "boot", "vbmeta", "dtbo", "persist", "efs")
    private val SAFE_SLOT_REGEX = Regex("^(_[ab])?$")

    suspend fun installModuleZip(
        context: Context,
        zipUri: Uri,
        onLogLine: (String) -> Unit
    ): FlashOperationResult = withContext(Dispatchers.IO) {
        if (!runCatching { Shell.getShell().isRoot }.getOrDefault(false)) {
            onLogLine("[!] Root access is unavailable (read-only mode).")
            return@withContext FlashOperationResult(false, "Root required to install modules")
        }

        val tempZip = File(context.cacheDir, "amt_module_${System.currentTimeMillis()}.zip")
        try {
            onLogLine("> Staging module archive into private cache...")
            copyUriToFile(context, zipUri, tempZip)
            onLogLine("> Staged ${tempZip.length() / 1024} KB -> ${tempZip.name}")

            val hasMagisk = Shell.cmd("command -v magisk >/dev/null 2>&1").exec().isSuccess
            val hasKsud = !hasMagisk && Shell.cmd("command -v ksud >/dev/null 2>&1").exec().isSuccess
            val hasApd = !hasMagisk && !hasKsud && Shell.cmd("command -v apd >/dev/null 2>&1").exec().isSuccess

            val installCmd = when {
                hasMagisk -> "magisk --install-module \"${tempZip.absolutePath}\""
                hasKsud -> "ksud module install \"${tempZip.absolutePath}\""
                hasApd -> "apd module install \"${tempZip.absolutePath}\""
                else -> {
                    onLogLine("[!] Neither magisk, ksud, nor apd binary found in PATH.")
                    return@withContext FlashOperationResult(false, "No supported module installer binary found")
                }
            }

            onLogLine("> $installCmd")
            val callback = createLineCallback(onLogLine)
            val result = Shell.cmd(installCmd).to(callback, callback).exec()
            if (result.isSuccess) {
                onLogLine("[OK] Module installation succeeded. Reboot to activate.")
                FlashOperationResult(true, "Module installed successfully")
            } else {
                onLogLine("[!] Installer exited with code ${result.code}")
                FlashOperationResult(false, "Module install failed (exit ${result.code})")
            }
        } catch (e: Exception) {
            CrashLogger.logError("MagiskFlasher", "Module zip install failed", e)
            onLogLine("[!] ${e.message}")
            FlashOperationResult(false, e.message ?: "Module installation error")
        } finally {
            runCatching { tempZip.delete() }
        }
    }

    /**
     * On-device stock boot.img / init_boot.img patcher using Magisk's boot_patch.sh,
     * ksud boot-patch, or apd boot-patch, saving output to /sdcard/Download/.
     */
    suspend fun patchBootImage(
        context: Context,
        imageUri: Uri,
        onLogLine: (String) -> Unit
    ): FlashOperationResult = withContext(Dispatchers.IO) {
        if (!runCatching { Shell.getShell().isRoot }.getOrDefault(false)) {
            onLogLine("[!] Root access is unavailable (read-only mode).")
            return@withContext FlashOperationResult(false, "Root required for on-device boot patching")
        }

        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val tempImg = File(context.cacheDir, "amt_stock_boot_$stamp.img")
        val outPath = "/sdcard/Download/AMT_patched_boot_$stamp.img"

        try {
            onLogLine("> Staging stock boot image...")
            copyUriToFile(context, imageUri, tempImg)
            if (tempImg.length() <= 0L) {
                onLogLine("[!] Selected boot image is empty.")
                return@withContext FlashOperationResult(false, "Selected image is empty")
            }
            onLogLine("> Staged ${tempImg.length() / 1024} KB stock image.")

            val hasMagiskPatch = Shell.cmd("test -f /data/adb/magisk/boot_patch.sh").exec().isSuccess
            val hasKsud = Shell.cmd("command -v ksud >/dev/null 2>&1").exec().isSuccess
            val hasApd = Shell.cmd("command -v apd >/dev/null 2>&1").exec().isSuccess

            val patchCmd = when {
                hasMagiskPatch -> {
                    "mkdir -p /sdcard/Download && cd /data/adb/magisk && " +
                        "sh /data/adb/magisk/boot_patch.sh \"${tempImg.absolutePath}\" && " +
                        "mv /data/adb/magisk/new-boot.img \"$outPath\" && sync"
                }

                hasKsud -> {
                    "mkdir -p /sdcard/Download && ksud boot-patch -b \"${tempImg.absolutePath}\" -o /sdcard/Download && " +
                        "LATEST=\$(ls -t /sdcard/Download/kernelsu_patched_*.img 2>/dev/null | head -n 1); " +
                        "[ -n \"\$LATEST\" ] && mv \"\$LATEST\" \"$outPath\" && sync"
                }

                hasApd -> {
                    "mkdir -p /sdcard/Download && apd boot-patch -b \"${tempImg.absolutePath}\" -o \"$outPath\" && sync"
                }

                else -> {
                    onLogLine("[!] No supported on-device patcher found (/data/adb/magisk/boot_patch.sh, ksud, or apd).")
                    return@withContext FlashOperationResult(false, "No on-device boot patcher available")
                }
            }

            onLogLine("> Running boot patcher...")
            val callback = createLineCallback(onLogLine)
            val res = Shell.cmd(patchCmd).to(callback, callback).exec()
            if (res.isSuccess && Shell.cmd("test -s \"$outPath\"").exec().isSuccess) {
                onLogLine("[OK] Patched boot image saved -> $outPath")
                FlashOperationResult(true, "Patched image saved to $outPath", outputPath = outPath)
            } else {
                onLogLine("[!] Patcher exited with code ${res.code}")
                FlashOperationResult(false, "Boot patching failed (exit ${res.code})")
            }
        } catch (e: Exception) {
            CrashLogger.logError("MagiskFlasher", "Boot image patch failed", e)
            onLogLine("[!] ${e.message}")
            FlashOperationResult(false, e.message ?: "Boot patching error")
        } finally {
            runCatching { tempImg.delete() }
        }
    }

    suspend fun flashPartitionImage(
        context: Context,
        imageUri: Uri,
        partitionBaseName: String,
        slotSuffix: String,
        onLogLine: (String) -> Unit
    ): FlashOperationResult = withContext(Dispatchers.IO) {
        if (!runCatching { Shell.getShell().isRoot }.getOrDefault(false)) {
            onLogLine("[!] Root access is unavailable (read-only mode).")
            return@withContext FlashOperationResult(false, "Root required to flash partitions")
        }
        if (partitionBaseName !in ALLOWED_FLASH_PARTITIONS || !SAFE_SLOT_REGEX.matches(slotSuffix)) {
            onLogLine("[!] Rejected unsafe partition target: $partitionBaseName$slotSuffix")
            return@withContext FlashOperationResult(false, "Invalid partition target")
        }

        val blockPath = "/dev/block/by-name/$partitionBaseName$slotSuffix"
        val tempImg = File(context.cacheDir, "amt_flash_${partitionBaseName}_${System.currentTimeMillis()}.img")
        try {
            onLogLine("> Verifying target block node $blockPath ...")
            val exists = Shell.cmd("test -e \"$blockPath\"").exec().isSuccess
            if (!exists) {
                onLogLine("[!] Target block device not found or kernel protected: $blockPath")
                return@withContext FlashOperationResult(false, "Partition $partitionBaseName$slotSuffix not found")
            }

            onLogLine("> Staging image into private cache...")
            copyUriToFile(context, imageUri, tempImg)
            if (tempImg.length() <= 0L) {
                onLogLine("[!] Selected image is empty (0 bytes).")
                return@withContext FlashOperationResult(false, "Selected image is empty")
            }
            onLogLine("> Flashing ${tempImg.length() / 1024} KB to $blockPath ...")

            val cmd = "dd if=\"${tempImg.absolutePath}\" of=\"$blockPath\" bs=4096 status=progress && sync"
            onLogLine("> $cmd")
            val callback = createLineCallback(onLogLine)
            val result = Shell.cmd(cmd).to(callback, callback).exec()
            if (result.isSuccess) {
                onLogLine("[OK] Flash + sync complete for $partitionBaseName$slotSuffix.")
                FlashOperationResult(true, "Flashed $partitionBaseName$slotSuffix successfully")
            } else {
                onLogLine("[!] dd exited with code ${result.code}")
                FlashOperationResult(false, "Flash failed (exit ${result.code})")
            }
        } catch (e: Exception) {
            CrashLogger.logError("MagiskFlasher", "Partition flash failed for $blockPath", e)
            onLogLine("[!] ${e.message}")
            FlashOperationResult(false, e.message ?: "Partition flash error")
        } finally {
            runCatching { tempImg.delete() }
        }
    }

    suspend fun backupPartitionImage(
        partitionBaseName: String,
        slotSuffix: String,
        onLogLine: (String) -> Unit
    ): FlashOperationResult = withContext(Dispatchers.IO) {
        if (!runCatching { Shell.getShell().isRoot }.getOrDefault(false)) {
            onLogLine("[!] Root access is unavailable (read-only mode).")
            return@withContext FlashOperationResult(false, "Root required to back up partitions")
        }
        if (partitionBaseName !in ALLOWED_FLASH_PARTITIONS || !SAFE_SLOT_REGEX.matches(slotSuffix)) {
            onLogLine("[!] Rejected unsafe partition target: $partitionBaseName$slotSuffix")
            return@withContext FlashOperationResult(false, "Invalid partition target")
        }

        val blockPath = "/dev/block/by-name/$partitionBaseName$slotSuffix"
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val outPath = "/sdcard/Download/AMT_Backups/AMT_${partitionBaseName}${slotSuffix}_$stamp.img"

        try {
            onLogLine("> Checking $blockPath ...")
            if (!Shell.cmd("test -e \"$blockPath\"").exec().isSuccess) {
                onLogLine("[!] Block node unavailable or kernel protected: $blockPath")
                return@withContext FlashOperationResult(false, "Partition $partitionBaseName$slotSuffix not accessible")
            }
            val cmd = "mkdir -p /sdcard/Download/AMT_Backups && dd if=\"$blockPath\" of=\"$outPath\" bs=4096 status=progress && sync"
            onLogLine("> $cmd")
            val callback = createLineCallback(onLogLine)
            val result = Shell.cmd(cmd).to(callback, callback).exec()
            if (result.isSuccess) {
                onLogLine("[OK] Saved stock backup -> $outPath")
                FlashOperationResult(true, "Saved backup to $outPath", outputPath = outPath)
            } else {
                onLogLine("[!] Backup failed (exit ${result.code})")
                FlashOperationResult(false, "Backup failed (exit ${result.code})")
            }
        } catch (e: Exception) {
            CrashLogger.logError("MagiskFlasher", "Partition backup failed for $blockPath", e)
            onLogLine("[!] ${e.message}")
            FlashOperationResult(false, e.message ?: "Partition backup error")
        }
    }

    /**
     * One-tap Critical Partition Vault backup: dumps init_boot, boot, vbmeta, dtbo,
     * and persist/efs (whichever nodes exist on this device) into /sdcard/Download/AMT_Backups/.
     */
    suspend fun backupCriticalPartitionVault(
        slotSuffix: String,
        onLogLine: (String) -> Unit
    ): FlashOperationResult = withContext(Dispatchers.IO) {
        if (!runCatching { Shell.getShell().isRoot }.getOrDefault(false)) {
            onLogLine("[!] Root access is unavailable (read-only mode).")
            return@withContext FlashOperationResult(false, "Root required for Critical Partition Vault")
        }
        if (!SAFE_SLOT_REGEX.matches(slotSuffix)) {
            return@withContext FlashOperationResult(false, "Invalid slot suffix")
        }

        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val vaultDir = "/sdcard/Download/AMT_Backups/vault_$stamp"
        Shell.cmd("mkdir -p \"$vaultDir\"").exec()
        onLogLine("> Starting Critical Partition Vault backup -> $vaultDir")

        var dumped = 0
        for (part in CRITICAL_VAULT_PARTITIONS) {
            val candidates = listOf(
                "/dev/block/by-name/$part$slotSuffix",
                "/dev/block/by-name/$part"
            ).distinct()
            val found = candidates.firstOrNull { path ->
                Shell.cmd("test -e \"$path\"").exec().isSuccess
            }
            if (found == null) {
                onLogLine("[WARN] Skipping $part (not present on this device)")
                continue
            }
            val dest = "$vaultDir/${found.substringAfterLast('/')}.img"
            onLogLine("> Dumping $found ...")
            val callback = createLineCallback(onLogLine)
            val res = Shell.cmd("dd if=\"$found\" of=\"$dest\" bs=4096 && sync").to(callback, callback).exec()
            if (res.isSuccess) {
                dumped++
                onLogLine("[OK] Backed up ${found.substringAfterLast('/')}.img")
            } else {
                onLogLine("[!] Failed dumping $found (exit ${res.code})")
            }
        }

        if (dumped > 0) {
            onLogLine("[OK] Vault complete: $dumped critical partition(s) saved in $vaultDir")
            FlashOperationResult(true, "Backed up $dumped partitions to $vaultDir", outputPath = vaultDir)
        } else {
            onLogLine("[!] No critical partitions were accessible.")
            FlashOperationResult(false, "No partitions accessible (Kernel Protected)")
        }
    }

    private fun copyUriToFile(context: Context, uri: Uri, dest: File) {
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(dest).use { output ->
                input.copyTo(output, bufferSize = 64 * 1024)
            }
        } ?: throw IllegalStateException("Unable to read selected file URI")
    }

    private fun createLineCallback(onLogLine: (String) -> Unit): CallbackList<String> {
        return object : CallbackList<String>() {
            override fun onAddElement(e: String?) {
                if (!e.isNullOrBlank()) {
                    onLogLine(e)
                }
            }
        }
    }
}
