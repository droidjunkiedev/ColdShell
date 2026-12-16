package com.droidjunkie.multitool.core

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.util.Random
import kotlin.coroutines.coroutineContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class PitchReading(
    val frequencyHz: Float,
    val noteName: String,
    val centsOff: Float
)

enum class NoiseColor(val label: String) {
    WHITE("White Noise"),
    PINK("Pink Noise"),
    BROWN("Brown Noise")
}

/**
 * Offline acoustic laboratory:
 * - Real-time Chromatic Pitch Tuner (autocorrelation + A4=440Hz note/cents)
 * - Mathematical White / Pink / Brown Noise Generator
 * - Air-Gap Acoustic FSK Data Modem (encode text to FSK PCM chirp & Goertzel decode)
 */
object AcousticStudioEngine {

    private val NOTE_NAMES = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

    fun frequencyToPitch(freqHz: Float): PitchReading {
        if (freqHz < 30f || freqHz > 4200f) return PitchReading(0f, "--", 0f)
        val midiExact = 69.0 + 12.0 * (ln(freqHz / 440.0) / ln(2.0))
        val midiRounded = midiExact.roundToInt()
        val cents = ((midiExact - midiRounded) * 100.0).toFloat()
        val noteIndex = ((midiRounded % 12) + 12) % 12
        val octave = (midiRounded / 12) - 1
        return PitchReading(freqHz, "${NOTE_NAMES[noteIndex]}$octave", cents)
    }

    /**
     * Estimates fundamental pitch from 16-bit PCM using normalized autocorrelation.
     */
    fun detectDominantPitchHz(samples: ShortArray, sampleRate: Int = 44100): Float {
        if (samples.size < 512) return 0f
        var energy = 0.0
        for (s in samples) energy += (s.toDouble() * s.toDouble())
        val rms = sqrt(energy / samples.size)
        if (rms < 180.0) return 0f

        val minLag = (sampleRate / 1200).coerceAtLeast(16)
        val maxLag = (sampleRate / 65).coerceAtMost(samples.size / 2)
        var bestLag = -1
        var bestCorr = 0.0
        val n = samples.size - maxLag

        for (lag in minLag..maxLag) {
            var corr = 0.0
            var i = 0
            while (i < n) {
                corr += samples[i].toDouble() * samples[i + lag].toDouble()
                i += 2
            }
            if (corr > bestCorr) {
                bestCorr = corr
                bestLag = lag
            }
        }
        return if (bestLag > 0) sampleRate.toFloat() / bestLag.toFloat() else 0f
    }

    /**
     * Generates a block of White, Pink (Voss-McCartney filter), or Brown (random-walk integrated) noise.
     */
    fun generateNoiseBlock(color: NoiseColor, sampleCount: Int, seed: Long = 42L): ShortArray {
        val rng = Random(seed)
        val out = ShortArray(sampleCount)
        var b0 = 0.0
        var b1 = 0.0
        var b2 = 0.0
        var lastBrown = 0.0

        for (i in 0 until sampleCount) {
            val white = rng.nextDouble() * 2.0 - 1.0
            val sample = when (color) {
                NoiseColor.WHITE -> white * 0.45
                NoiseColor.PINK -> {
                    b0 = 0.99765 * b0 + white * 0.0990460
                    b1 = 0.96300 * b1 + white * 0.2965164
                    b2 = 0.57000 * b2 + white * 1.0526913
                    ((b0 + b1 + b2 + white * 0.1848) * 0.14).coerceIn(-0.95, 0.95)
                }

                NoiseColor.BROWN -> {
                    lastBrown = (lastBrown + (0.04 * white)).coerceIn(-1.0, 1.0)
                    lastBrown * 0.7
                }
            }
            out[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    suspend fun streamNoise(color: NoiseColor, volume: Float = 0.6f) = withContext(Dispatchers.Default) {
        val sampleRate = 44100
        val block = generateNoiseBlock(color, sampleRate * 2, System.nanoTime())
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(8192)
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        track.setVolume(volume.coerceIn(0.05f, 1f))
        track.play()
        try {
            while (coroutineContext.isActive) {
                track.write(block, 0, block.size)
            }
        } finally {
            runCatching {
                track.stop()
                track.release()
            }
        }
    }

    // Air-Gap FSK Data Modem (Preamble 0xAA + length byte + UTF-8 bytes)
    fun encodeTextToFskPcm(
        text: String,
        ultrasonic: Boolean = false,
        sampleRate: Int = 44100,
        samplesPerBit: Int = 441 // 10ms per bit -> 100 bps
    ): ShortArray {
        val payload = text.toByteArray(Charsets.UTF_8).take(64).toByteArray()
        val frame = ByteArray(2 + payload.size)
        frame[0] = 0xAA.toByte()
        frame[1] = payload.size.toByte()
        System.arraycopy(payload, 0, frame, 2, payload.size)

        val f0 = if (ultrasonic) 17200.0 else 1800.0
        val f1 = if (ultrasonic) 18400.0 else 2400.0
        val totalBits = frame.size * 8
        val pcm = ShortArray(totalBits * samplesPerBit)

        var outIdx = 0
        for (b in frame) {
            val unsigned = b.toInt() and 0xFF
            for (bitPos in 7 downTo 0) {
                val bit = (unsigned shr bitPos) and 1
                val freq = if (bit == 1) f1 else f0
                for (n in 0 until samplesPerBit) {
                    pcm[outIdx++] = (sin(2.0 * PI * freq * n / sampleRate) * 24000.0).toInt().toShort()
                }
            }
        }
        return pcm
    }

    fun decodeFskPcmToText(
        pcm: ShortArray,
        ultrasonic: Boolean = false,
        sampleRate: Int = 44100,
        samplesPerBit: Int = 441
    ): String? {
        val totalBits = pcm.size / samplesPerBit
        if (totalBits < 16) return null

        val f0 = if (ultrasonic) 17200.0 else 1800.0
        val f1 = if (ultrasonic) 18400.0 else 2400.0

        val bytes = ByteArray(totalBits / 8)
        for (byteIdx in bytes.indices) {
            var value = 0
            for (bitPos in 0 until 8) {
                val bitIndex = byteIdx * 8 + bitPos
                val start = bitIndex * samplesPerBit
                val p0 = goertzelPower(pcm, start, samplesPerBit, f0, sampleRate)
                val p1 = goertzelPower(pcm, start, samplesPerBit, f1, sampleRate)
                value = (value shl 1) or if (p1 > p0) 1 else 0
            }
            bytes[byteIdx] = value.toByte()
        }

        if ((bytes[0].toInt() and 0xFF) != 0xAA) return null
        val len = bytes[1].toInt() and 0xFF
        if (len <= 0 || 2 + len > bytes.size) return null
        return String(bytes, 2, len, Charsets.UTF_8)
    }

    suspend fun playPcmOnce(pcm: ShortArray, sampleRate: Int = 44100) = withContext(Dispatchers.Default) {
        if (pcm.isEmpty()) return@withContext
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
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(pcm.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.write(pcm, 0, pcm.size)
        track.play()
        val durationMs = (pcm.size * 1000L) / sampleRate + 150L
        kotlinx.coroutines.delay(durationMs)
        runCatching {
            track.stop()
            track.release()
        }
    }

    private fun goertzelPower(
        samples: ShortArray,
        offset: Int,
        length: Int,
        targetFreq: Double,
        sampleRate: Int
    ): Double {
        val omega = 2.0 * PI * targetFreq / sampleRate
        val coeff = 2.0 * cos(omega)
        var sPrev = 0.0
        var sPrev2 = 0.0
        for (i in 0 until length) {
            val s = samples[offset + i].toDouble() + coeff * sPrev - sPrev2
            sPrev2 = sPrev
            sPrev = s
        }
        return sPrev2 * sPrev2 + sPrev * sPrev - coeff * sPrev * sPrev2
    }
}
