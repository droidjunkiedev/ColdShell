package com.droidjunkie.multitool.core

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.coroutineContext
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sin

enum class AcousticWaveform(val label: String, val description: String) {
    WATER_EJECT_165("165 Hz Eject Pulse", "Pulsed 165 Hz low-frequency tone to dislodge water/dust"),
    SWEEP_20_20K("20 Hz – 20 kHz Sweep", "Full-range logarithmic speaker & ear test sweep"),
    TONE_440("440 Hz Reference", "Pure concert A4 sine wave tone")
}

object AcousticEngine {
    private const val SAMPLE_RATE = 44100

    suspend fun playWaveform(
        waveform: AcousticWaveform,
        durationSeconds: Float = 8f,
        balance: Float = 0f // -1f = Left, 0f = Center, +1f = Right
    ) = withContext(Dispatchers.Default) {
        val totalSamples = (SAMPLE_RATE * durationSeconds).toInt().coerceAtLeast(SAMPLE_RATE)
        val chunkFrames = 2048
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(chunkFrames * 4)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        val clampedBal = balance.coerceIn(-1f, 1f)
        val leftGain = if (clampedBal > 0f) 1f - clampedBal else 1f
        val rightGain = if (clampedBal < 0f) 1f + clampedBal else 1f
        val buffer = ShortArray(chunkFrames * 2)

        try {
            track.play()
            var sampleIdx = 0
            var phase = 0.0
            val logRatio = ln(20_000.0 / 20.0)

            while (coroutineContext.isActive && sampleIdx < totalSamples) {
                val frames = minOf(chunkFrames, totalSamples - sampleIdx)
                for (i in 0 until frames) {
                    val global = sampleIdx + i
                    val progress = global.toDouble() / totalSamples.toDouble()
                    val freq = when (waveform) {
                        AcousticWaveform.WATER_EJECT_165 -> 165.0
                        AcousticWaveform.TONE_440 -> 440.0
                        AcousticWaveform.SWEEP_20_20K -> 20.0 * exp(logRatio * progress)
                    }
                    val amp = when (waveform) {
                        AcousticWaveform.WATER_EJECT_165 -> {
                            // 4 Hz modulation pulse for effective water ejection
                            val mod = 0.55 + 0.45 * sin(2.0 * PI * 4.0 * global / SAMPLE_RATE)
                            0.85 * mod
                        }
                        else -> 0.72
                    }
                    phase += 2.0 * PI * freq / SAMPLE_RATE
                    if (phase > 2.0 * PI) phase -= 2.0 * PI
                    val sample = sin(phase) * amp * Short.MAX_VALUE
                    buffer[i * 2] = (sample * leftGain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    buffer[i * 2 + 1] = (sample * rightGain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
                track.write(buffer, 0, frames * 2)
                sampleIdx += frames
            }
        } catch (e: Exception) {
            CrashLogger.logError("AcousticEngine", "AudioTrack playback failed", e)
            throw e
        } finally {
            runCatching { track.pause() }
            runCatching { track.flush() }
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }
}

object VoiceVaultManager {
    fun audioDirectory(context: Context): File = File(context.filesDir, "audio")

    fun createRecorder(context: Context): Pair<MediaRecorder, File> {
        val dir = audioDirectory(context).apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val outFile = File(dir, "memo_$stamp.m4a")
        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
        recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        recorder.setAudioEncodingBitRate(128_000)
        recorder.setAudioSamplingRate(44_100)
        recorder.setOutputFile(outFile.absolutePath)
        recorder.prepare()
        return recorder to outFile
    }

    fun listVoiceMemos(context: Context): List<File> {
        val dir = audioDirectory(context)
        if (!dir.exists() || !dir.isDirectory) return emptyList()
        return dir.listFiles { f -> f.isFile && f.extension.equals("m4a", ignoreCase = true) }
            ?.sortedByDescending { it.lastModified() } ?: emptyList()
    }

    fun deleteVoiceMemo(file: File): Boolean = runCatching { file.exists() && file.delete() }.getOrDefault(false)

    fun getShareUri(context: Context, file: File): Uri {
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun createPlayer(file: File, onComplete: () -> Unit): MediaPlayer {
        return MediaPlayer().apply {
            setDataSource(file.absolutePath)
            setOnCompletionListener { onComplete() }
            prepare()
        }
    }
}
