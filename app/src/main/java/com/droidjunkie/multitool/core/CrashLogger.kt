package com.droidjunkie.multitool.core

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.droidjunkie.multitool.BuildConfig
import com.droidjunkie.multitool.shell.ShellBackend
import com.droidjunkie.multitool.shell.UnifiedShellRouter
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CrashLogger {
    const val SUPPORT_EMAIL = "supportdroidjunkie@gmail.com"
    val APP_VERSION: String
        get() = BuildConfig.VERSION_NAME
    private const val PREFS_NAME = "crash_logger_prefs"
    private const val KEY_UNREPORTED_PATH = "unreported_crash_path"
    private const val MAX_EMAIL_BODY_CHARS = 19_000
    private const val MAX_RETAINED_LOGS = 40

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var installed = false

    @Volatile
    var activeModule: String = "home"

    fun init(context: Context) {
        appContext = context.applicationContext
        if (installed) return
        synchronized(this) {
            if (installed) return
            val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                runCatching {
                    val saved = writeReportFile(
                        context = context.applicationContext,
                        module = activeModule,
                        message = "Uncaught exception on thread '${thread.name}'",
                        throwable = throwable,
                        prefix = "crash"
                    )
                    context.applicationContext
                        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        .edit()
                        .putString(KEY_UNREPORTED_PATH, saved.absolutePath)
                        .commit()
                }
                defaultHandler?.uncaughtException(thread, throwable)
            }
            installed = true
        }
    }

    fun logsDirectory(context: Context): File = File(context.filesDir, "logs")

    fun logError(module: String, message: String, throwable: Throwable? = null): File? {
        val ctx = appContext ?: return null
        return runCatching {
            writeReportFile(
                context = ctx,
                module = module,
                message = message,
                throwable = throwable,
                prefix = "error"
            )
        }.getOrNull()
    }

    fun generateTestLog(context: Context): File {
        return writeReportFile(
            context = context.applicationContext,
            module = "DiagnosticsTest",
            message = "User-triggered diagnostic test log (non-fatal)",
            throwable = IllegalStateException("Synthetic flight-recorder self-test"),
            prefix = "test"
        )
    }

    fun hasUnreportedCrash(context: Context): Boolean {
        return getUnreportedCrashFile(context) != null
    }

    fun getUnreportedCrashFile(context: Context): File? {
        val path = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_UNREPORTED_PATH, null)
            ?: return null
        val file = File(path)
        return if (file.exists() && file.isFile) file else null
    }

    fun markUnreportedCrashHandled(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_UNREPORTED_PATH)
            .apply()
    }

    fun listLogs(context: Context): List<File> {
        val dir = logsDirectory(context)
        if (!dir.exists() || !dir.isDirectory) return emptyList()
        return dir.listFiles { f -> f.isFile && f.extension.equals("txt", ignoreCase = true) }
            ?.sortedByDescending { it.lastModified() } ?: emptyList()
    }

    fun clearLogs(context: Context): Int {
        markUnreportedCrashHandled(context)
        val dir = logsDirectory(context)
        if (!dir.exists() || !dir.isDirectory) return 0
        var deleted = 0
        dir.listFiles()?.forEach { f ->
            if (f.isFile && f.delete()) deleted++
        }
        return deleted
    }

    fun buildDeviceHeader(modeLabel: String = resolveCurrentModeLabel()): String {
        val mfg = Build.MANUFACTURER?.takeIf { it.isNotBlank() } ?: "Android"
        val model = Build.MODEL?.takeIf { it.isNotBlank() } ?: "Device"
        val rel = Build.VERSION.RELEASE?.takeIf { it.isNotBlank() } ?: "Unknown"
        return "ColdShell v$APP_VERSION | $mfg $model | Android $rel (API ${Build.VERSION.SDK_INT}) | Mode: $modeLabel"
    }

    fun resolveCurrentModeLabel(): String = when (UnifiedShellRouter.status.value.activeBackend) {
        ShellBackend.ROOT -> "Root"
        ShellBackend.LOCAL_ADB -> "ADB"
        ShellBackend.UNPRIVILEGED -> "Offline"
    }

    fun buildEmailIntent(logFile: File): Intent {
        val subject = "[ColdShell Bug] ${logFile.nameWithoutExtension}"
        val rawBody = runCatching { logFile.readText() }
            .getOrDefault("Unable to read log file: ${logFile.name}")
        val prefixed = if (rawBody.startsWith("ColdShell v")) {
            rawBody
        } else {
            "${buildDeviceHeader()}\n\n$rawBody"
        }
        val safeBody = formatBodyForEmail(prefixed)
        val mailtoUri = Uri.parse(
            "mailto:$SUPPORT_EMAIL?subject=${Uri.encode(subject)}&body=${Uri.encode(safeBody)}"
        )
        return Intent(Intent.ACTION_SENDTO).apply {
            data = mailtoUri
        }
    }

    /**
     * Attempts to launch an email client for [logFile]. Returns `true` if a mail client handled
     * the intent, or `false` when no email app is installed so the UI can show Copy / Save .txt fallback.
     */
    fun tryLaunchEmailClient(context: Context, logFile: File): Boolean {
        val intent = buildEmailIntent(logFile).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            val resolved = intent.resolveActivity(context.packageManager)
            if (resolved == null) {
                false
            } else {
                context.startActivity(intent)
                true
            }
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    internal fun formatBodyForEmail(rawText: String): String {
        return if (rawText.length <= MAX_EMAIL_BODY_CHARS) {
            rawText
        } else {
            rawText.take(MAX_EMAIL_BODY_CHARS) + "\n\n... [truncated to fit mailto URI limit]"
        }
    }

    internal fun buildReportContent(
        module: String,
        message: String,
        throwable: Throwable?,
        timestampIso: String
    ): String {
        val stackTrace = if (throwable != null) {
            StringWriter().also { sw ->
                PrintWriter(sw).use { pw -> throwable.printStackTrace(pw) }
            }.toString()
        } else {
            "(no exception stack trace)"
        }

        val exceptionType = throwable?.javaClass?.name ?: "None"
        return buildString {
            appendLine(buildDeviceHeader())
            appendLine("=== ColdShell Flight Recorder ===")
            appendLine("App Version: $APP_VERSION")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Android OS: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Active Module: $module")
            appendLine("Timestamp: $timestampIso")
            appendLine("Exception Type: $exceptionType")
            appendLine("Summary: $message")
            appendLine()
            appendLine("--- Stack Trace ---")
            appendLine(stackTrace)
        }
    }

    private fun writeReportFile(
        context: Context,
        module: String,
        message: String,
        throwable: Throwable?,
        prefix: String
    ): File {
        val dir = logsDirectory(context).apply { mkdirs() }
        val now = Date()
        val fileStamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(now)
        val isoStamp = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US).format(now)
        val file = File(dir, "${prefix}_$fileStamp.txt")

        val content = buildReportContent(
            module = module,
            message = message,
            throwable = throwable,
            timestampIso = isoStamp
        )
        file.writeText(content)
        pruneOldLogs(dir)
        return file
    }

    private fun pruneOldLogs(dir: File) {
        val files = dir.listFiles { f -> f.isFile && f.extension.equals("txt", true) }
            ?.sortedByDescending { it.lastModified() }
            ?: return
        if (files.size > MAX_RETAINED_LOGS) {
            files.drop(MAX_RETAINED_LOGS).forEach { it.delete() }
        }
    }
}
