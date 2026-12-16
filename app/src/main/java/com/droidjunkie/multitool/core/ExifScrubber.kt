package com.droidjunkie.multitool.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class CleanOutputFormat(val label: String, val extension: String, val mimeType: String) {
    JPEG("JPEG", "jpg", "image/jpeg"),
    PNG("PNG", "png", "image/png"),
    WEBP("WebP", "webp", "image/webp")
}

enum class DownscalePreset(val label: String, val maxDimensionPx: Int?) {
    ORIGINAL("Original", null),
    HD_2048("2048px", 2048),
    MED_1280("1280px", 1280),
    SMALL_800("800px", 800)
}

enum class ScrubMode(val label: String) {
    WIPE_ALL("Wipe All Metadata"),
    SELECTIVE("Selective Tags")
}

data class SelectiveTagOptions(
    val stripGps: Boolean = true,
    val stripCameraDevice: Boolean = true,
    val stripTimestamps: Boolean = true,
    val stripAuthorComments: Boolean = true
)

data class ScrubOptions(
    val format: CleanOutputFormat = CleanOutputFormat.JPEG,
    val quality: Int = 92,
    val downscale: DownscalePreset = DownscalePreset.ORIGINAL,
    val mode: ScrubMode = ScrubMode.WIPE_ALL,
    val selective: SelectiveTagOptions = SelectiveTagOptions()
)

data class ExifMetadataEntry(
    val label: String,
    val value: String,
    val isSensitive: Boolean = false
)

data class ExifReport(
    val entries: List<ExifMetadataEntry>,
    val hasGpsData: Boolean,
    val orientation: Int
) {
    val sensitiveCount: Int
        get() = entries.count { it.isSensitive }
}

data class ScrubResult(
    val outputFile: File,
    val outputUri: Uri,
    val displayName: String,
    val removedTagCount: Int,
    val hadGpsData: Boolean
)

object ExifScrubber {
    private val inspectedTags: List<Triple<String, String, Boolean>> = listOf(
        Triple(ExifInterface.TAG_MAKE, "Camera Make", true),
        Triple(ExifInterface.TAG_MODEL, "Camera Model", true),
        Triple(ExifInterface.TAG_LENS_MODEL, "Lens Model", false),
        Triple(ExifInterface.TAG_SOFTWARE, "Software", true),
        Triple(ExifInterface.TAG_DATETIME_ORIGINAL, "Date Taken", true),
        Triple(ExifInterface.TAG_DATETIME, "Date Modified", true),
        Triple(ExifInterface.TAG_ARTIST, "Artist / Author", true),
        Triple(ExifInterface.TAG_COPYRIGHT, "Copyright", true),
        Triple(ExifInterface.TAG_BODY_SERIAL_NUMBER, "Serial Number", true),
        Triple(ExifInterface.TAG_IMAGE_UNIQUE_ID, "Unique Image ID", true),
        Triple(ExifInterface.TAG_USER_COMMENT, "User Comment", true),
        Triple(ExifInterface.TAG_IMAGE_WIDTH, "Width (px)", false),
        Triple(ExifInterface.TAG_IMAGE_LENGTH, "Height (px)", false)
    )

    private val gpsTags = listOf(
        ExifInterface.TAG_GPS_LATITUDE,
        ExifInterface.TAG_GPS_LATITUDE_REF,
        ExifInterface.TAG_GPS_LONGITUDE,
        ExifInterface.TAG_GPS_LONGITUDE_REF,
        ExifInterface.TAG_GPS_ALTITUDE,
        ExifInterface.TAG_GPS_ALTITUDE_REF,
        ExifInterface.TAG_GPS_TIMESTAMP,
        ExifInterface.TAG_GPS_DATESTAMP,
        ExifInterface.TAG_GPS_PROCESSING_METHOD,
        ExifInterface.TAG_GPS_SPEED,
        ExifInterface.TAG_GPS_IMG_DIRECTION
    )

    private val cameraDeviceTags = listOf(
        ExifInterface.TAG_MAKE,
        ExifInterface.TAG_MODEL,
        ExifInterface.TAG_LENS_MAKE,
        ExifInterface.TAG_LENS_MODEL,
        ExifInterface.TAG_LENS_SERIAL_NUMBER,
        ExifInterface.TAG_BODY_SERIAL_NUMBER,
        ExifInterface.TAG_SOFTWARE,
        ExifInterface.TAG_IMAGE_UNIQUE_ID
    )

    private val timestampTags = listOf(
        ExifInterface.TAG_DATETIME,
        ExifInterface.TAG_DATETIME_ORIGINAL,
        ExifInterface.TAG_DATETIME_DIGITIZED,
        ExifInterface.TAG_OFFSET_TIME,
        ExifInterface.TAG_OFFSET_TIME_ORIGINAL,
        ExifInterface.TAG_OFFSET_TIME_DIGITIZED,
        ExifInterface.TAG_SUBSEC_TIME,
        ExifInterface.TAG_SUBSEC_TIME_ORIGINAL
    )

    private val authorCommentTags = listOf(
        ExifInterface.TAG_ARTIST,
        ExifInterface.TAG_COPYRIGHT,
        ExifInterface.TAG_USER_COMMENT,
        ExifInterface.TAG_IMAGE_DESCRIPTION,
        ExifInterface.TAG_MAKER_NOTE
    )

    suspend fun inspectExif(context: Context, uri: Uri): ExifReport = withContext(Dispatchers.IO) {
        val entries = mutableListOf<ExifMetadataEntry>()
        var hasGps = false
        var orientation = ExifInterface.ORIENTATION_NORMAL

        context.contentResolver.openInputStream(uri)?.use { stream ->
            val exif = ExifInterface(stream)
            orientation = exif.getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )

            val latLong = exif.latLong
            if (latLong != null) {
                hasGps = true
                entries += ExifMetadataEntry(
                    label = "GPS Location",
                    value = String.format(Locale.US, "%.5f, %.5f", latLong[0], latLong[1]),
                    isSensitive = true
                )
            }

            val gpsDate = exif.getAttribute(ExifInterface.TAG_GPS_DATESTAMP)
            if (!gpsDate.isNullOrBlank()) {
                hasGps = true
                entries += ExifMetadataEntry(
                    label = "GPS Datestamp",
                    value = gpsDate,
                    isSensitive = true
                )
            }

            for ((tag, label, sensitive) in inspectedTags) {
                val value = exif.getAttribute(tag)?.trim()
                if (!value.isNullOrEmpty() && value != "0") {
                    entries += ExifMetadataEntry(
                        label = label,
                        value = value,
                        isSensitive = sensitive
                    )
                }
            }
        } ?: throw IOException("Unable to read image stream")

        ExifReport(
            entries = entries,
            hasGpsData = hasGps,
            orientation = orientation
        )
    }

    /**
     * Processes the selected image and saves it permanently inside `context.filesDir/cleaned/`.
     */
    suspend fun scrubToPrivateVault(
        context: Context,
        sourceUri: Uri,
        options: ScrubOptions = ScrubOptions()
    ): ScrubResult = withContext(Dispatchers.IO) {
        val report = inspectExif(context, sourceUri)
        val outDir = cleanedDirectory(context).apply { mkdirs() }

        if (options.mode == ScrubMode.SELECTIVE &&
            options.format == CleanOutputFormat.JPEG &&
            options.downscale == DownscalePreset.ORIGINAL
        ) {
            val fileName = buildScrubbedFileName("jpg")
            val outFile = File(outDir, fileName)
            val copied = copySourceStream(context, sourceUri, outFile)
            if (copied) {
                val strippedCount = runCatching {
                    val exif = ExifInterface(outFile.absolutePath)
                    var removed = 0
                    val tagsToRemove = buildList {
                        if (options.selective.stripGps) addAll(gpsTags)
                        if (options.selective.stripCameraDevice) addAll(cameraDeviceTags)
                        if (options.selective.stripTimestamps) addAll(timestampTags)
                        if (options.selective.stripAuthorComments) addAll(authorCommentTags)
                    }
                    tagsToRemove.forEach { tag ->
                        if (exif.getAttribute(tag) != null) {
                            exif.setAttribute(tag, null)
                            removed++
                        }
                    }
                    exif.saveAttributes()
                    removed
                }.getOrNull()

                if (strippedCount != null) {
                    return@withContext ScrubResult(
                        outputFile = outFile,
                        outputUri = getShareUri(context, outFile),
                        displayName = fileName,
                        removedTagCount = strippedCount,
                        hadGpsData = report.hasGpsData
                    )
                } else {
                    outFile.delete()
                }
            }
        }

        // Wipe-All or format/resolution conversion via clean pixel re-encode
        val oriented = decodeOrientedBitmap(context, sourceUri, report.orientation)
        val finalBitmap = scaleIfNeeded(oriented, options.downscale.maxDimensionPx)
        val fileName = buildScrubbedFileName(options.format.extension)
        val outFile = File(outDir, fileName)

        try {
            val compressFormat = resolveCompressFormat(options.format)
            val clampedQuality = options.quality.coerceIn(10, 100)
            FileOutputStream(outFile).use { out ->
                if (!finalBitmap.compress(compressFormat, clampedQuality, out)) {
                    throw IOException("Failed to encode cleaned image")
                }
            }
        } catch (e: Exception) {
            CrashLogger.logError("ExifScrubber", "Failed during image scrub/encode", e)
            outFile.delete()
            throw e
        } finally {
            if (finalBitmap !== oriented) oriented.recycle()
            finalBitmap.recycle()
        }

        ScrubResult(
            outputFile = outFile,
            outputUri = getShareUri(context, outFile),
            displayName = fileName,
            removedTagCount = report.entries.size,
            hadGpsData = report.hasGpsData
        )
    }

    fun cleanedDirectory(context: Context): File = File(context.filesDir, "cleaned")

    fun getShareUri(context: Context, file: File): Uri {
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    fun listCleanedFiles(context: Context): List<File> {
        val dir = cleanedDirectory(context)
        if (!dir.exists() || !dir.isDirectory) return emptyList()
        val allowed = setOf("jpg", "jpeg", "png", "webp")
        return dir.listFiles { file ->
            file.isFile && file.extension.lowercase() in allowed
        }?.sortedByDescending { it.lastModified() } ?: emptyList()
    }

    fun deleteCleanedFile(file: File): Boolean {
        return runCatching { file.exists() && file.delete() }.getOrDefault(false)
    }

    private fun copySourceStream(context: Context, uri: Uri, dest: File): Boolean {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output -> input.copyTo(output) }
            } ?: return false
            true
        }.getOrDefault(false)
    }

    @Suppress("DEPRECATION")
    private fun resolveCompressFormat(format: CleanOutputFormat): Bitmap.CompressFormat =
        when (format) {
            CleanOutputFormat.JPEG -> Bitmap.CompressFormat.JPEG
            CleanOutputFormat.PNG -> Bitmap.CompressFormat.PNG
            CleanOutputFormat.WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                Bitmap.CompressFormat.WEBP
            }
        }

    private fun scaleIfNeeded(source: Bitmap, maxDim: Int?): Bitmap {
        if (maxDim == null) return source
        val longest = maxOf(source.width, source.height)
        if (longest <= maxDim) return source
        val scale = maxDim.toFloat() / longest.toFloat()
        val newW = maxOf(1, (source.width * scale).toInt())
        val newH = maxOf(1, (source.height * scale).toInt())
        return Bitmap.createScaledBitmap(source, newW, newH, true)
    }

    private fun decodeOrientedBitmap(
        context: Context,
        sourceUri: Uri,
        orientation: Int
    ): Bitmap {
        val rawBitmap = context.contentResolver.openInputStream(sourceUri)?.use { input ->
            BitmapFactory.decodeStream(input)
        } ?: throw IOException("Unable to decode image")

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.preScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.preScale(-1f, 1f)
            }
            else -> return rawBitmap
        }

        val transformed = Bitmap.createBitmap(
            rawBitmap,
            0,
            0,
            rawBitmap.width,
            rawBitmap.height,
            matrix,
            true
        )
        if (transformed !== rawBitmap) rawBitmap.recycle()
        return transformed
    }

    private fun buildScrubbedFileName(extension: String): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
        return "cleaned_$stamp.$extension"
    }
}
