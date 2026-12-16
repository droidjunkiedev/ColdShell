package com.droidjunkie.multitool.core

import android.content.Context
import com.droidjunkie.multitool.data.AppPreferences
import com.droidjunkie.multitool.data.MultiToolDatabase
import com.droidjunkie.multitool.data.PreferencesManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

data class StorageBucket(
    val id: String,
    val label: String,
    val description: String,
    val fileCount: Int,
    val bytes: Long,
    val canPurgeFiles: Boolean = true
)

data class StorageSnapshot(
    val buckets: List<StorageBucket>,
    val totalBytes: Long
)

object StorageManager {
    private val managedFolders = listOf(
        Triple("receipts", "Receipt Photos", "filesDir/receipts/"),
        Triple("cleaned", "Scrubbed Photos & Stego PNGs", "filesDir/cleaned/"),
        Triple("pdfs", "Scanned & Vault PDFs", "filesDir/pdfs/"),
        Triple("apks", "Extracted APKs", "filesDir/apks/"),
        Triple("media", "Stripped Video/Audio", "filesDir/media/"),
        Triple("audio", "Voice Vault Memos", "filesDir/audio/"),
        Triple("backups", "Partition & Hosts Backups", "filesDir/backups/"),
        Triple("logs", "Diagnostic Logs", "filesDir/logs/"),
        Triple("shared", "Shared QR Exports", "filesDir/shared/")
    )

    suspend fun inspectStorage(context: Context): StorageSnapshot = withContext(Dispatchers.IO) {
        val buckets = mutableListOf<StorageBucket>()

        val dbFile = context.getDatabasePath(MultiToolDatabase.DATABASE_NAME)
        val dbWal = File("${dbFile.absolutePath}-wal")
        val dbShm = File("${dbFile.absolutePath}-shm")
        val dbBytes = listOf(dbFile, dbWal, dbShm).sumOf { if (it.exists()) it.length() else 0L }
        buckets += StorageBucket(
            id = "room_db",
            label = "Room SQLite Database",
            description = "Alerts, clips, links, receipts, Wi-Fi, intervals, ledger",
            fileCount = 1,
            bytes = dbBytes,
            canPurgeFiles = false
        )

        for ((folder, label, desc) in managedFolders) {
            val dir = File(context.filesDir, folder)
            val (count, size) = measureDir(dir)
            buckets += StorageBucket(
                id = folder,
                label = label,
                description = desc,
                fileCount = count,
                bytes = size,
                canPurgeFiles = true
            )
        }

        StorageSnapshot(
            buckets = buckets,
            totalBytes = buckets.sumOf { it.bytes }
        )
    }

    suspend fun purgeFolder(context: Context, folderId: String): Int = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, folderId)
        deleteDirectoryContents(dir)
    }

    suspend fun runRetentionPurge(context: Context): Int = withContext(Dispatchers.IO) {
        val prefs = PreferencesManager.getInstance(context).current
        val db = MultiToolDatabase.getInstance(context)
        val now = System.currentTimeMillis()
        var totalRemoved = 0

        fun cutoff(moduleId: String): Long? = prefs.retentionRules[moduleId]?.millis?.let { now - it }

        cutoff(AppPreferences.MODULE_NOTIFICATIONS)?.let {
            totalRemoved += db.notificationLogDao().deleteOlderThan(it)
        }
        cutoff(AppPreferences.MODULE_CLIPBOARD)?.let {
            totalRemoved += db.clipboardSnapDao().deleteOlderThan(it)
        }
        cutoff(AppPreferences.MODULE_LINKS)?.let {
            totalRemoved += db.sanitizedLinkDao().deleteOlderThan(it)
        }
        cutoff(AppPreferences.MODULE_RECEIPTS)?.let { cut ->
            val oldReceipts = db.receiptDao().getAllOnce().filter { it.timestamp < cut }
            oldReceipts.forEach { ReceiptParser.deleteReceiptPhoto(it.photoPath) }
            totalRemoved += db.receiptDao().deleteOlderThan(cut)
        }
        cutoff(AppPreferences.MODULE_CLEANED)?.let {
            totalRemoved += deleteFilesOlderThan(File(context.filesDir, "cleaned"), it)
        }
        cutoff(AppPreferences.MODULE_PDFS)?.let {
            totalRemoved += deleteFilesOlderThan(File(context.filesDir, "pdfs"), it)
        }
        cutoff(AppPreferences.MODULE_MEDIA)?.let {
            totalRemoved += deleteFilesOlderThan(File(context.filesDir, "media"), it)
        }
        cutoff(AppPreferences.MODULE_AUDIO)?.let {
            totalRemoved += deleteFilesOlderThan(File(context.filesDir, "audio"), it)
        }
        cutoff(AppPreferences.MODULE_APKS)?.let {
            totalRemoved += deleteFilesOlderThan(File(context.filesDir, "apks"), it)
        }

        totalRemoved
    }

    /**
     * Double-confirmed Panic Wipe: clears every Room table and deletes every subfolder in filesDir
     * and temporary captures in cacheDir.
     */
    suspend fun panicWipeAll(context: Context): Unit = withContext(Dispatchers.IO) {
        val db = MultiToolDatabase.getInstance(context)
        db.notificationLogDao().clearAll()
        db.clipboardSnapDao().clearAll()
        db.sanitizedLinkDao().clearAll()
        db.receiptDao().clearAll()
        db.qrHistoryDao().clearAll()
        db.wifiCredentialDao().clearAll()
        db.intervalTimerDao().clearAll()
        db.ledgerEntryDao().clearAll()
        db.waypointDao().clearAll()
        db.totpAccountDao().clearAll()
        db.rootSnippetDao().clearAll()

        context.filesDir.listFiles()?.forEach { child ->
            child.deleteRecursively()
        }
        File(context.cacheDir, "captures").deleteRecursively()
        File(context.cacheDir, "shared").deleteRecursively()
    }

    fun formatBytes(bytes: Long): String {
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
            bytes < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
            else -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
        }
    }

    private fun measureDir(dir: File): Pair<Int, Long> {
        if (!dir.exists() || !dir.isDirectory) return 0 to 0L
        var count = 0
        var total = 0L
        dir.walkTopDown().filter { it.isFile }.forEach { f ->
            count++
            total += f.length()
        }
        return count to total
    }

    private fun deleteDirectoryContents(dir: File): Int {
        if (!dir.exists() || !dir.isDirectory) return 0
        var removed = 0
        dir.listFiles()?.forEach { child ->
            if (child.isDirectory) {
                removed += deleteDirectoryContents(child)
                child.delete()
            } else if (child.delete()) {
                removed++
            }
        }
        return removed
    }

    fun getTempCacheBytes(context: Context): Long = measureDir(context.cacheDir).second

    suspend fun clearTempCache(context: Context): Long = withContext(Dispatchers.IO) {
        val before = measureDir(context.cacheDir).second
        deleteDirectoryContents(context.cacheDir)
        val after = measureDir(context.cacheDir).second
        (before - after).coerceAtLeast(0L)
    }

    /**
     * Automatically removes scratch files inside context.cacheDir older than 24 hours
     * (cached PDF page renders, EXIF staging copies, OCR temp captures).
     */
    suspend fun purgeOldCacheFiles(
        context: Context,
        maxAgeMillis: Long = 24L * 60L * 60L * 1000L
    ): Long = withContext(Dispatchers.IO) {
        val cutoff = System.currentTimeMillis() - maxAgeMillis
        purgeOldFilesInDir(context.cacheDir, cutoff)
    }

    internal fun purgeOldFilesInDir(dir: File, cutoffMillis: Long): Long {
        if (!dir.exists() || !dir.isDirectory) return 0L
        var freedBytes = 0L
        dir.listFiles()?.forEach { child ->
            if (child.isDirectory) {
                freedBytes += purgeOldFilesInDir(child, cutoffMillis)
                if (child.listFiles()?.isEmpty() == true) {
                    child.delete()
                }
            } else if (child.isFile && child.lastModified() < cutoffMillis) {
                val len = child.length()
                if (child.delete()) freedBytes += len
            }
        }
        return freedBytes
    }

    private fun deleteFilesOlderThan(dir: File, cutoffMillis: Long): Int {
        if (!dir.exists() || !dir.isDirectory) return 0
        var removed = 0
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.lastModified() < cutoffMillis && file.delete()) {
                removed++
            }
        }
        return removed
    }
}
