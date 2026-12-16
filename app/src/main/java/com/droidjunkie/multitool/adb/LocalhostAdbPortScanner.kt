package com.droidjunkie.multitool.adb

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket

object LocalhostAdbPortScanner {

    /**
     * Scans loopback ephemeral ports (30000..49999) in parallel (~150ms)
     * to locate active Wireless Debugging ports when mDNS is delayed or blocked.
     */
    suspend fun findOpenLoopbackPorts(
        portRange: IntRange = 30000..49999,
        timeoutMs: Int = 40,
        concurrency: Int = 128
    ): List<Int> = withContext(Dispatchers.IO) {
        val semaphore = Semaphore(concurrency)
        portRange.map { port ->
            async {
                semaphore.withPermit {
                    if (isPortOpen("127.0.0.1", port, timeoutMs)) port else null
                }
            }
        }.awaitAll().filterNotNull()
    }

    private fun isPortOpen(host: String, port: Int, timeoutMs: Int): Boolean {
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), timeoutMs)
                true
            }
        } catch (_: Exception) {
            false
        }
    }
}
