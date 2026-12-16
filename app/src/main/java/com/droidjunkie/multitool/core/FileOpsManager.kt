package com.droidjunkie.multitool.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class DeviceStorageStats(
    val totalBytes: Long,
    val freeBytes: Long,
    val usedBytes: Long
) {
    val usedFraction: Float
        get() = if (totalBytes > 0L) (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

enum class ExplorerCategory(val label: String) {
    ALL("All"),
    DOWNLOADS("Downloads"),
    DOCUMENTS("Documents"),
    APKS("APKs"),
    IMAGES("Images"),
    ARCHIVES("Archives")
}

enum class FileSortMode(val label: String) {
    NAME("Name"),
    DATE("Newest"),
    SIZE("Largest")
}

object FileOpsManager {
    fun externalRoot(): File = Environment.getExternalStorageDirectory()

    fun hasAllFilesAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            true
        }
    }

    fun readDeviceStorageStats(): DeviceStorageStats {
        return runCatching {
            val stat = StatFs(externalRoot().absolutePath)
            val total = stat.totalBytes
            val free = stat.availableBytes
            DeviceStorageStats(
                totalBytes = total,
                freeBytes = free,
                usedBytes = (total - free).coerceAtLeast(0L)
            )
        }.getOrDefault(DeviceStorageStats(0L, 0L, 0L))
    }

    suspend fun listDirectory(
        dir: File,
        category: ExplorerCategory,
        sortMode: FileSortMode
    ): List<File> = withContext(Dispatchers.IO) {
        val targetDir = when (category) {
            ExplorerCategory.DOWNLOADS -> File(externalRoot(), Environment.DIRECTORY_DOWNLOADS)
            ExplorerCategory.DOCUMENTS -> File(externalRoot(), Environment.DIRECTORY_DOCUMENTS)
            else -> dir
        }

        val raw = targetDir.listFiles()?.toList().orEmpty()
        val filtered = when (category) {
            ExplorerCategory.APKS -> raw.filter { it.isDirectory || it.extension.equals("apk", true) }
            ExplorerCategory.IMAGES -> raw.filter {
                it.isDirectory || it.extension.lowercase() in setOf("jpg", "jpeg", "png", "webp", "gif", "heic")
            }
            ExplorerCategory.ARCHIVES -> raw.filter {
                it.isDirectory || it.extension.lowercase() in setOf("zip", "tar", "gz", "7z", "rar")
            }
            else -> raw
        }

        val comparator = when (sortMode) {
            FileSortMode.NAME -> compareBy<File>({ !it.isDirectory }, { it.name.lowercase() })
            FileSortMode.DATE -> compareBy<File>({ !it.isDirectory }, { -it.lastModified() })
            FileSortMode.SIZE -> compareBy<File>({ !it.isDirectory }, { -it.length() })
        }
        filtered.sortedWith(comparator)
    }

    fun createFolder(parent: File, name: String): Boolean {
        val clean = name.trim().replace("/", "_")
        if (clean.isEmpty()) return false
        return File(parent, clean).mkdirs()
    }

    fun renameFile(file: File, newName: String): Boolean {
        val clean = newName.trim().replace("/", "_")
        if (clean.isEmpty()) return false
        val target = File(file.parentFile ?: return false, clean)
        return file.renameTo(target)
    }

    fun deleteRecursively(file: File): Boolean = runCatching { file.deleteRecursively() }.getOrDefault(false)

    suspend fun compressToZip(source: File): File = withContext(Dispatchers.IO) {
        val parent = source.parentFile ?: throw IOException("No parent directory")
        val destZip = File(parent, "${source.nameWithoutExtension}.zip")
        try {
            ZipOutputStream(BufferedOutputStream(FileOutputStream(destZip))).use { zos ->
                fun addEntry(file: File, basePath: String) {
                    val entryName = if (basePath.isEmpty()) file.name else "$basePath/${file.name}"
                    if (file.isDirectory) {
                        file.listFiles()?.forEach { child -> addEntry(child, entryName) }
                    } else {
                        zos.putNextEntry(ZipEntry(entryName))
                        BufferedInputStream(FileInputStream(file)).use { input ->
                            input.copyTo(zos)
                        }
                        zos.closeEntry()
                    }
                }
                addEntry(source, "")
            }
            destZip
        } catch (e: Exception) {
            CrashLogger.logError("FileOpsManager", "ZIP compression failed", e)
            destZip.delete()
            throw e
        }
    }

    suspend fun extractZip(zipFile: File): File = withContext(Dispatchers.IO) {
        val parent = zipFile.parentFile ?: throw IOException("No parent directory")
        val destDir = File(parent, zipFile.nameWithoutExtension).apply { mkdirs() }
        val canonicalDest = destDir.canonicalPath
        try {
            ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val outFile = File(destDir, entry.name)
                    if (!outFile.canonicalPath.startsWith(canonicalDest + File.separator) &&
                        outFile.canonicalPath != canonicalDest
                    ) {
                        throw IOException("Blocked unsafe ZIP path traversal: ${entry.name}")
                    }
                    if (entry.isDirectory) {
                        outFile.mkdirs()
                    } else {
                        outFile.parentFile?.mkdirs()
                        FileOutputStream(outFile).use { out -> zis.copyTo(out) }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            destDir
        } catch (e: Exception) {
            CrashLogger.logError("FileOpsManager", "ZIP extraction failed", e)
            throw e
        }
    }

    fun getShareUri(context: Context, file: File): Uri {
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun guessMimeType(file: File): String = when (file.extension.lowercase()) {
        "pdf" -> "application/pdf"
        "apk" -> "application/vnd.android.package-archive"
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "mp4" -> "video/mp4"
        "m4a", "mp3" -> "audio/*"
        "zip", "djzip" -> "application/zip"
        "txt", "json", "xml", "log", "md" -> "text/plain"
        else -> "*/*"
    }

    /**
     * 3-Pass Secure File Shredder: overwrites file bytes 3 times with SecureRandom noise + fsync
     * before unlinking.
     */
    suspend fun shredFile3Pass(target: File): Boolean = withContext(Dispatchers.IO) {
        try {
            if (target.isDirectory) {
                target.listFiles()?.forEach { shredFile3Pass(it) }
                return@withContext target.delete()
            }
            if (!target.exists()) return@withContext false
            val len = target.length()
            if (len > 0L) {
                val rng = SecureRandom()
                val buf = ByteArray(64 * 1024)
                RandomAccessFile(target, "rws").use { raf ->
                    repeat(3) {
                        raf.seek(0L)
                        var remaining = len
                        while (remaining > 0L) {
                            val chunk = minOf(buf.size.toLong(), remaining).toInt()
                            rng.nextBytes(buf)
                            raf.write(buf, 0, chunk)
                            remaining -= chunk
                        }
                        raf.fd.sync()
                    }
                }
            }
            target.delete()
        } catch (e: Exception) {
            CrashLogger.logError("FileOpsManager", "3-pass secure shred failed", e)
            false
        }
    }

    /**
     * Zips a file/folder and encrypts the resulting archive with PBKDF2 + AES-256-GCM (.djzip).
     */
    suspend fun createEncryptedArchive(source: File, passphrase: String): File =
        withContext(Dispatchers.IO) {
            require(passphrase.length >= 6) { "Archive passphrase must be at least 6 characters" }
            val parent = source.parentFile ?: throw IOException("No parent directory")
            val dest = File(parent, "${source.nameWithoutExtension}.djzip")
            try {
                val zipBytes = ByteArrayOutputStream()
                ZipOutputStream(BufferedOutputStream(zipBytes)).use { zos ->
                    fun addEntry(f: File, basePath: String) {
                        val entryName = if (basePath.isEmpty()) f.name else "$basePath/${f.name}"
                        if (f.isDirectory) {
                            f.listFiles()?.forEach { addEntry(it, entryName) }
                        } else {
                            zos.putNextEntry(ZipEntry(entryName))
                            BufferedInputStream(FileInputStream(f)).use { it.copyTo(zos) }
                            zos.closeEntry()
                        }
                    }
                    addEntry(source, "")
                }
                val encrypted = VaultBackupManager.encryptPayload(zipBytes.toByteArray(), passphrase)
                dest.writeBytes(encrypted)
                dest
            } catch (e: Exception) {
                CrashLogger.logError("FileOpsManager", "Encrypted archive creation failed", e)
                dest.delete()
                throw e
            }
        }

    /**
     * Batch-resizes images and applies diagonal tiled watermark text, saving clean JPEGs to filesDir/cleaned/.
     */
    suspend fun batchResizeAndWatermark(
        context: Context,
        uris: List<Uri>,
        maxDimensionPx: Int,
        watermarkText: String
    ): List<File> = withContext(Dispatchers.IO) {
        val outDir = ExifScrubber.cleanedDirectory(context).apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val saved = mutableListOf<File>()

        uris.forEachIndexed { idx, uri ->
            try {
                val src = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                    ?: return@forEachIndexed
                val longest = maxOf(src.width, src.height)
                val scaled = if (longest > maxDimensionPx && maxDimensionPx > 0) {
                    val ratio = maxDimensionPx.toFloat() / longest.toFloat()
                    Bitmap.createScaledBitmap(
                        src,
                        maxOf(1, (src.width * ratio).toInt()),
                        maxOf(1, (src.height * ratio).toInt()),
                        true
                    ).also { if (it !== src) src.recycle() }
                } else {
                    src
                }

                val mutable = scaled.copy(Bitmap.Config.ARGB_8888, true)
                if (mutable !== scaled) scaled.recycle()

                try {
                    if (watermarkText.isNotBlank()) {
                        val canvas = Canvas(mutable)
                        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.argb(115, 255, 255, 255)
                            textSize = (minOf(mutable.width, mutable.height) * 0.055f).coerceIn(24f, 84f)
                            isFakeBoldText = true
                            setShadowLayer(4f, 2f, 2f, Color.argb(140, 0, 0, 0))
                        }
                        canvas.save()
                        canvas.rotate(-28f, mutable.width / 2f, mutable.height / 2f)
                        val stepX = (paint.measureText(watermarkText) + 120f).coerceAtLeast(240f)
                        val stepY = (paint.textSize * 3.8f).coerceAtLeast(140f)
                        var y = -mutable.height.toFloat()
                        while (y < mutable.height * 2f) {
                            var x = -mutable.width.toFloat()
                            while (x < mutable.width * 2f) {
                                canvas.drawText(watermarkText, x, y, paint)
                                x += stepX
                            }
                            y += stepY
                        }
                        canvas.restore()
                    }
                    val outFile = File(outDir, "watermarked_${stamp}_${idx + 1}.jpg")
                    FileOutputStream(outFile).use { out ->
                        mutable.compress(Bitmap.CompressFormat.JPEG, 92, out)
                    }
                    saved += outFile
                } finally {
                    mutable.recycle()
                }
            } catch (e: Exception) {
                CrashLogger.logError("FileOpsManager", "Batch watermark failed on item $idx", e)
            }
        }
        saved
    }

    /**
     * Scans a directory tree (bounded depth) for SHA-256 duplicate files and empty subdirectories.
     */
    suspend fun scanDuplicatesAndEmptyFolders(
        rootDir: File,
        maxFiles: Int = 800
    ): Pair<List<List<File>>, List<File>> = withContext(Dispatchers.IO) {
        val bySize = mutableMapOf<Long, MutableList<File>>()
        val emptyDirs = mutableListOf<File>()
        var scanned = 0

        fun walk(dir: File, depth: Int) {
            if (depth > 5 || scanned >= maxFiles) return
            val children = dir.listFiles() ?: return
            if (children.isEmpty() && dir != rootDir) {
                emptyDirs += dir
                return
            }
            for (c in children) {
                if (scanned >= maxFiles) break
                if (c.isDirectory) {
                    if (!c.name.startsWith(".")) walk(c, depth + 1)
                } else if (c.isFile && c.length() > 0L) {
                    scanned++
                    bySize.getOrPut(c.length()) { mutableListOf() }.add(c)
                }
            }
        }
        walk(rootDir, 0)

        val dupGroups = mutableListOf<List<File>>()
        val md = java.security.MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(16 * 1024)
        for ((_, candidates) in bySize) {
            if (candidates.size < 2) continue
            val byHash = mutableMapOf<String, MutableList<File>>()
            for (f in candidates) {
                runCatching {
                    md.reset()
                    FileInputStream(f).use { fis ->
                        var total = 0
                        while (total < 2 * 1024 * 1024) {
                            val r = fis.read(buf)
                            if (r <= 0) break
                            md.update(buf, 0, r)
                            total += r
                        }
                    }
                    val hash = md.digest().joinToString("") { "%02x".format(it) }
                    byHash.getOrPut(hash) { mutableListOf() }.add(f)
                }
            }
            byHash.values.filter { it.size >= 2 }.forEach { dupGroups += it }
        }
        dupGroups to emptyDirs
    }

    /**
     * Sequential Write, Sequential Read, and 4KB Random Read/Write UFS/USB benchmark in MB/s.
     */
    suspend fun runStorageSpeedBenchmark(
        targetDir: File,
        sizeMb: Int = 16
    ): StorageSpeedBenchmarkResult = withContext(Dispatchers.IO) {
        val safeMb = sizeMb.coerceIn(4, 64)
        val benchFile = File(targetDir, ".dj_bench_${System.currentTimeMillis()}.tmp")
        val chunk = ByteArray(256 * 1024) { (it * 17).toByte() }
        val totalBytes = safeMb * 1024L * 1024L
        try {
            // 1. Sequential Write
            val wStart = System.nanoTime()
            FileOutputStream(benchFile).use { fos ->
                repeat(safeMb * 4) { fos.write(chunk) }
                fos.fd.sync()
            }
            val wSec = ((System.nanoTime() - wStart).coerceAtLeast(1L)) / 1_000_000_000.0
            val seqWriteMbS = (totalBytes / (1024.0 * 1024.0)) / wSec

            // 2. Sequential Read
            val rStart = System.nanoTime()
            FileInputStream(benchFile).use { fis ->
                while (fis.read(chunk) > 0) { /* consume */ }
            }
            val rSec = ((System.nanoTime() - rStart).coerceAtLeast(1L)) / 1_000_000_000.0
            val seqReadMbS = (totalBytes / (1024.0 * 1024.0)) / rSec

            // 3. 4KB Random Read/Write (512 ops = 2 MB)
            val block4k = ByteArray(4096) { 0x5A }
            val rng = SecureRandom()
            val maxBlocks = (totalBytes / 4096L).toInt().coerceAtLeast(1)
            val rndStart = System.nanoTime()
            RandomAccessFile(benchFile, "rw").use { raf ->
                repeat(512) { idx ->
                    val pos = rng.nextInt(maxBlocks) * 4096L
                    raf.seek(pos)
                    if (idx % 2 == 0) raf.write(block4k) else raf.read(block4k)
                }
            }
            val rndSec = ((System.nanoTime() - rndStart).coerceAtLeast(1L)) / 1_000_000_000.0
            val rnd4kMbS = ((512.0 * 4096.0) / (1024.0 * 1024.0)) / rndSec

            StorageSpeedBenchmarkResult(
                targetPath = targetDir.absolutePath,
                testSizeMb = safeMb,
                seqWriteMbPerSec = seqWriteMbS.toFloat(),
                seqReadMbPerSec = seqReadMbS.toFloat(),
                random4kMbPerSec = rnd4kMbS.toFloat()
            )
        } finally {
            benchFile.delete()
        }
    }
}

data class StorageSpeedBenchmarkResult(
    val targetPath: String,
    val testSizeMb: Int,
    val seqWriteMbPerSec: Float,
    val seqReadMbPerSec: Float,
    val random4kMbPerSec: Float
)
