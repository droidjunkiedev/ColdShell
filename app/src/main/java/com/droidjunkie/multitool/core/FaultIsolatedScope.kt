package com.droidjunkie.multitool.core

import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Provides fault-isolated SupervisorJob + Dispatchers.IO execution scopes with bounded
 * timeouts (default 8_000L ms). Any unhandled or caught failure is recorded in CrashLogger
 * so one failing subsystem never impacts other modules or the main UI thread.
 */
object FaultIsolatedScope {
    const val DEFAULT_TIMEOUT_MS = 8_000L

    fun createSubsystemScope(subsystem: String): CoroutineScope {
        val handler = CoroutineExceptionHandler { _, throwable ->
            CrashLogger.logError(subsystem, "Isolated subsystem exception", throwable)
        }
        return CoroutineScope(SupervisorJob() + Dispatchers.IO + handler)
    }

    suspend fun <T> runIsolated(
        subsystem: String,
        timeoutMs: Long = DEFAULT_TIMEOUT_MS,
        fallback: T,
        block: suspend () -> T
    ): T {
        return withContext(Dispatchers.IO) {
            try {
                withTimeoutOrNull(timeoutMs) {
                    block()
                } ?: run {
                    CrashLogger.logError(subsystem, "Operation timed out after ${timeoutMs}ms")
                    fallback
                }
            } catch (t: Throwable) {
                CrashLogger.logError(subsystem, "Isolated operation failed: ${t.message}", t)
                fallback
            }
        }
    }
}
