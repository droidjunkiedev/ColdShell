package com.droidjunkie.multitool.core

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class MediaStripAction(val label: String, val description: String, val extension: String) {
    MUTE_VIDEO("Mute Audio Track", "Removes audio and container metadata from MP4", "mp4"),
    EXTRACT_AUDIO("Extract .m4a Audio", "Extracts audio-only track without video or tags", "m4a"),
    STRIP_METADATA("Strip Container Tags", "Remuxes video & audio cleanly without metadata tags", "mp4")
}

data class MediaStripResult(
    val outputFile: File,
    val outputUri: Uri,
    val action: MediaStripAction,
    val tracksCopied: Int
)

object MediaStripper {
    fun mediaDirectory(context: Context): File = File(context.filesDir, "media")

    suspend fun inspectMediaMetadata(context: Context, uri: Uri): List<Pair<String, String>> =
        withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                val fields = listOf(
                    MediaMetadataRetriever.METADATA_KEY_DURATION to "Duration (ms)",
                    MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH to "Width",
                    MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT to "Height",
                    MediaMetadataRetriever.METADATA_KEY_LOCATION to "GPS Location",
                    MediaMetadataRetriever.METADATA_KEY_DATE to "Creation Date",
                    MediaMetadataRetriever.METADATA_KEY_TITLE to "Title",
                    MediaMetadataRetriever.METADATA_KEY_ARTIST to "Artist",
                    MediaMetadataRetriever.METADATA_KEY_ALBUM to "Album",
                    MediaMetadataRetriever.METADATA_KEY_MIMETYPE to "MIME Type",
                    MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO to "Has Audio",
                    MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO to "Has Video"
                )
                fields.mapNotNull { (key, label) ->
                    val value = retriever.extractMetadata(key)?.trim()
                    if (!value.isNullOrEmpty()) label to value else null
                }
            } finally {
                runCatching { retriever.release() }
            }
        }

    suspend fun processMedia(
        context: Context,
        sourceUri: Uri,
        action: MediaStripAction
    ): MediaStripResult = withContext(Dispatchers.IO) {
        val dir = mediaDirectory(context).apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val prefix = when (action) {
            MediaStripAction.MUTE_VIDEO -> "muted"
            MediaStripAction.EXTRACT_AUDIO -> "audio"
            MediaStripAction.STRIP_METADATA -> "clean_vid"
        }
        val outFile = File(dir, "${prefix}_$stamp.${action.extension}")

        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        var started = false

        try {
            extractor.setDataSource(context, sourceUri, null)
            val trackMapping = LinkedHashMap<Int, Int>()
            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            // Preserve video rotation hint so vertical videos stay upright
            if (action != MediaStripAction.EXTRACT_AUDIO) {
                val retriever = MediaMetadataRetriever()
                val rotation = runCatching {
                    retriever.setDataSource(context, sourceUri)
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull()
                }.getOrNull()
                runCatching { retriever.release() }
                if (rotation != null && rotation in listOf(0, 90, 180, 270)) {
                    muxer.setOrientationHint(rotation)
                }
            }

            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                val include = when (action) {
                    MediaStripAction.MUTE_VIDEO -> mime.startsWith("video/")
                    MediaStripAction.EXTRACT_AUDIO -> mime.startsWith("audio/")
                    MediaStripAction.STRIP_METADATA -> mime.startsWith("video/") || mime.startsWith("audio/")
                }
                if (include) {
                    val dstIndex = muxer.addTrack(format)
                    trackMapping[i] = dstIndex
                    extractor.selectTrack(i)
                }
            }

            if (trackMapping.isEmpty()) {
                throw IOException("No compatible ${action.label.lowercase()} track found in selected file")
            }

            muxer.start()
            started = true

            val bufferSize = 1024 * 1024
            val byteBuffer = ByteBuffer.allocate(bufferSize)
            val bufferInfo = MediaCodec.BufferInfo()

            while (true) {
                bufferInfo.offset = 0
                bufferInfo.size = extractor.readSampleData(byteBuffer, 0)
                if (bufferInfo.size < 0) {
                    bufferInfo.size = 0
                    break
                }
                val srcTrack = extractor.sampleTrackIndex
                val dstTrack = trackMapping[srcTrack]
                if (dstTrack != null) {
                    bufferInfo.presentationTimeUs = extractor.sampleTime
                    bufferInfo.flags = extractor.sampleFlags
                    muxer.writeSampleData(dstTrack, byteBuffer, bufferInfo)
                }
                extractor.advance()
            }

            MediaStripResult(
                outputFile = outFile,
                outputUri = getShareUri(context, outFile),
                action = action,
                tracksCopied = trackMapping.size
            )
        } catch (e: Exception) {
            outFile.delete()
            throw e
        } finally {
            if (started) {
                runCatching { muxer?.stop() }
            }
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
        }
    }

    fun listMediaFiles(context: Context): List<File> {
        val dir = mediaDirectory(context)
        if (!dir.exists() || !dir.isDirectory) return emptyList()
        return dir.listFiles { f -> f.isFile && (f.extension.equals("mp4", true) || f.extension.equals("m4a", true)) }
            ?.sortedByDescending { it.lastModified() } ?: emptyList()
    }

    fun deleteMediaFile(file: File): Boolean = runCatching { file.exists() && file.delete() }.getOrDefault(false)

    fun getShareUri(context: Context, file: File): Uri {
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }
}
