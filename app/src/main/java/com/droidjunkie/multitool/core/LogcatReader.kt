package com.droidjunkie.multitool.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader

object LogcatReader {
    suspend fun readRecentLogs(
        maxLines: Int = 250,
        minLevel: String = "V", // V, D, I, W, E
        filterText: String = ""
    ): List<String> = withContext(Dispatchers.IO) {
        runCatching {
            val pid = android.os.Process.myPid()
            val proc = ProcessBuilder("logcat", "-d", "-v", "time", "--pid=$pid", "*:$minLevel")
                .redirectErrorStream(true)
                .start()
            val lines = BufferedReader(InputStreamReader(proc.inputStream)).use { br ->
                br.readLines()
            }
            proc.waitFor()
            val query = filterText.trim().lowercase()
            val filtered = if (query.isEmpty()) lines
            else lines.filter { it.lowercase().contains(query) }
            filtered.takeLast(maxLines)
        }.getOrElse { e ->
            listOf("Unable to read logcat: ${e.message}")
        }
    }
}
