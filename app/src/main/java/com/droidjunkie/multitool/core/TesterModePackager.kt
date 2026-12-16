package com.droidjunkie.multitool.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.droidjunkie.multitool.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class TesterBundleResult(
    val zipFile: File,
    val summaryText: String,
    val includedLogCount: Int
)

/**
 * Tester Mode diagnostics packager: bundles Device SoC hardware profile + sanitized crash/error
 * logs (never private vault contents) into a single `.zip` or email draft to supportdroidjunkie@gmail.com.
 */
object TesterModePackager {

    fun buildSanitizedProfileSummary(profile: DeviceHardwareProfile): String = buildString {
        appendLine("=== ColdShell Diagnostic Profile ===")
        appendLine("App Version: ${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE})")
        appendLine("Device: ${profile.manufacturer} ${profile.model} (${profile.deviceDisplayName})")
        appendLine("OS / Skin: ${profile.osLabel} / ${profile.deviceSkin.displayName} (API ${Build.VERSION.SDK_INT})")
        appendLine("GrapheneOS Detected: ${profile.isGrapheneOS}")
        appendLine("SoC Family: ${profile.socFamily.displayName}")
        appendLine("SoC Model / Platform: ${profile.socModelLabel} / ${profile.boardPlatform}")
        appendLine("A/B Slot: ${profile.abSlotSuffix.ifBlank { "Single" }} (Boot Partition: ${profile.activeBootPartitionName})")
        appendLine("Max Refresh Rate: ${profile.maxRefreshRateHz} Hz")
        appendLine("CPU Policies: ${profile.cpuPolicies.joinToString(", ").ifBlank { "Kernel Protected" }}")
        appendLine("Primary Block Device: ${profile.primaryBlockDevice}")
        appendLine("Modem / Baseband: ${profile.modemBoard.ifBlank { "N/A" }} / ${profile.basebandVersion.ifBlank { "N/A" }}")
        appendLine("Privacy Guarantee: Zero user vault data, receipts, credentials, or clipboard included.")
    }

    suspend fun createDiagnosticZipBundle(
        context: Context,
        profile: DeviceHardwareProfile
    ): TesterBundleResult = withContext(Dispatchers.IO) {
        val logsDir = File(context.filesDir, "logs").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val zipFile = File(logsDir, "AMT_TesterBundle_${BuildConfig.VERSION_NAME}_$stamp.zip")
        val summaryText = buildSanitizedProfileSummary(profile)

        val logFiles = CrashLogger.listLogs(context).take(15)
        ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
            zos.putNextEntry(ZipEntry("device_soc_profile.txt"))
            zos.write(summaryText.toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            logFiles.forEach { log ->
                runCatching {
                    zos.putNextEntry(ZipEntry("logs/${log.name}"))
                    FileInputStream(log).use { it.copyTo(zos) }
                    zos.closeEntry()
                }
            }
        }
        TesterBundleResult(zipFile, summaryText, logFiles.size)
    }

    fun buildTesterEmailDraftIntent(profile: DeviceHardwareProfile, latestLogPreview: String = ""): Intent {
        val subject = "[ColdShell ${BuildConfig.VERSION_NAME} Diagnostic Report] ${profile.manufacturer} ${profile.model}"
        val body = buildString {
            appendLine(buildSanitizedProfileSummary(profile))
            if (latestLogPreview.isNotBlank()) {
                appendLine()
                appendLine("=== Latest Log Excerpt ===")
                appendLine(latestLogPreview.take(8000))
            }
        }.take(18_000)

        val uri = Uri.parse(
            "mailto:${CrashLogger.SUPPORT_EMAIL}?subject=${Uri.encode(subject)}&body=${Uri.encode(body)}"
        )
        return Intent(Intent.ACTION_SENDTO, uri)
    }
}
