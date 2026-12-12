package com.example.audio

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class PcmAudioData(
    val samples: ShortArray,
    val sampleRate: Int,
    val channels: Int = 1
) {
    val durationMs: Long
        get() = if (sampleRate <= 0 || channels <= 0) 0L
        else (samples.size.toLong() * 1000L) / (sampleRate.toLong() * channels.toLong())
}

object AudioDspProcessor {
    const val DEFAULT_SAMPLE_RATE = 24000

    fun pcmBytesToShorts(pcmBytes: ByteArray): ShortArray {
        val sampleCount = pcmBytes.size / 2
        val shorts = ShortArray(sampleCount)
        ByteBuffer.wrap(pcmBytes, 0, sampleCount * 2)
            .order(ByteOrder.LITTLE_ENDIAN)
            .asShortBuffer()
            .get(shorts)
        return shorts
    }

    fun shortsToPcmBytes(samples: ShortArray): ByteArray {
        val bytes = ByteArray(samples.size * 2)
        ByteBuffer.wrap(bytes)
            .order(ByteOrder.LITTLE_ENDIAN)
            .asShortBuffer()
            .put(samples)
        return bytes
    }

    /**
     * Applies independent pitch shift (0.5..2.0) and speed scaling (0.5..2.0)
     * to mono 16-bit PCM audio using overlap-add time-scale modification + resampling.
     */
    fun applySpeedAndPitch(
        input: ShortArray,
        sampleRate: Int,
        speed: Float,
        pitch: Float
    ): ShortArray {
        if (input.isEmpty()) return input
        val clampedSpeed = speed.coerceIn(0.65f, 1.65f)
        val clampedPitch = pitch.coerceIn(0.65f, 1.50f)

        val needsSpeed = abs(clampedSpeed - 1.0f) > 0.02f
        val needsPitch = abs(clampedPitch - 1.0f) > 0.02f
        if (!needsSpeed && !needsPitch) return input

        // Total time-stretch ratio before resampling so final duration = original / speed
        // while frequency shifts by pitch.
        val timeStretchFactor = clampedPitch / clampedSpeed
        val stretched = if (abs(timeStretchFactor - 1.0f) > 0.02f) {
            olaTimeStretch(input, sampleRate, timeStretchFactor)
        } else {
            input
        }

        return if (needsPitch) {
            linearResample(stretched, clampedPitch)
        } else {
            stretched
        }
    }

    /**
     * Overlap-add (Hann-windowed) time-scale modification.
     * stretchFactor > 1.0 makes audio longer; < 1.0 makes audio shorter.
     */
    private fun olaTimeStretch(
        input: ShortArray,
        sampleRate: Int,
        stretchFactor: Float
    ): ShortArray {
        val windowSize = (sampleRate * 0.032f).roundToInt().coerceIn(256, 2048)
        val hopOut = windowSize / 2
        val hopIn = max(1, (hopOut / stretchFactor).roundToInt())
        if (input.size <= windowSize) return input

        val numFrames = ((input.size - windowSize) / hopIn) + 1
        val outLen = (numFrames - 1) * hopOut + windowSize
        val accum = FloatArray(outLen)
        val norm = FloatArray(outLen)

        val hann = FloatArray(windowSize) { i ->
            (0.5 * (1.0 - cos(2.0 * PI * i / (windowSize - 1)))).toFloat()
        }

        for (frame in 0 until numFrames) {
            val inStart = frame * hopIn
            val outStart = frame * hopOut
            if (inStart + windowSize > input.size) break
            for (i in 0 until windowSize) {
                val w = hann[i]
                accum[outStart + i] += input[inStart + i] * w
                norm[outStart + i] += w
            }
        }

        return ShortArray(outLen) { i ->
            val v = if (norm[i] > 1e-4f) accum[i] / norm[i] else accum[i]
            v.roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    /**
     * Linear interpolation resampler: step > 1.0 raises pitch and shortens length.
     */
    fun linearResample(input: ShortArray, step: Float): ShortArray {
        if (input.isEmpty() || step <= 0f) return input
        val outLen = max(1, (input.size / step).roundToInt())
        val out = ShortArray(outLen)
        val lastIdx = input.size - 1
        for (i in 0 until outLen) {
            val pos = i * step
            val idx = pos.toInt()
            val frac = pos - idx
            val s0 = input[min(idx, lastIdx)].toFloat()
            val s1 = input[min(idx + 1, lastIdx)].toFloat()
            val sample = s0 + (s1 - s0) * frac
            out[i] = sample.roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    /**
     * Resamples audio from [srcRate] to [dstRate] mono.
     */
    fun resampleRate(input: ShortArray, srcRate: Int, dstRate: Int): ShortArray {
        if (srcRate == dstRate || input.isEmpty()) return input
        return linearResample(input, srcRate.toFloat() / dstRate.toFloat())
    }

    /**
     * Extracts normalized RMS amplitude envelope (0f..1f) at ~25 bins per second (40ms per bin)
     * for smooth lip-sync avatar animation and waveform visualization.
     */
    fun extractAmplitudeEnvelope(samples: ShortArray, sampleRate: Int, binMs: Int = 40): FloatArray {
        if (samples.isEmpty() || sampleRate <= 0) return FloatArray(1) { 0f }
        val binSamples = max(1, (sampleRate * binMs) / 1000)
        val binCount = max(1, (samples.size + binSamples - 1) / binSamples)
        val envelope = FloatArray(binCount)
        var peak = 0.001f

        for (b in 0 until binCount) {
            val start = b * binSamples
            val end = min(samples.size, start + binSamples)
            var sumSq = 0.0
            for (i in start until end) {
                val n = samples[i] / 32768.0
                sumSq += n * n
            }
            val rms = sqrt(sumSq / max(1, end - start)).toFloat()
            envelope[b] = rms
            if (rms > peak) peak = rms
        }

        val scale = if (peak > 0.02f) 1f / peak else 1f
        for (b in envelope.indices) {
            envelope[b] = (envelope[b] * scale).coerceIn(0f, 1f)
        }
        return envelope
    }

    fun writeWavFile(file: File, samples: ShortArray, sampleRate: Int, channels: Int = 1) {
        file.parentFile?.mkdirs()
        val pcmBytes = shortsToPcmBytes(samples)
        val byteRate = sampleRate * channels * 2
        val blockAlign = channels * 2
        val dataSize = pcmBytes.size
        val chunkSize = 36 + dataSize

        FileOutputStream(file).use { out ->
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
                put("RIFF".toByteArray(Charsets.US_ASCII))
                putInt(chunkSize)
                put("WAVE".toByteArray(Charsets.US_ASCII))
                put("fmt ".toByteArray(Charsets.US_ASCII))
                putInt(16) // PCM fmt chunk size
                putShort(1) // PCM format
                putShort(channels.toShort())
                putInt(sampleRate)
                putInt(byteRate)
                putShort(blockAlign.toShort())
                putShort(16) // bits per sample
                put("data".toByteArray(Charsets.US_ASCII))
                putInt(dataSize)
            }
            out.write(header.array())
            out.write(pcmBytes)
        }
    }

    fun readWavFile(file: File): PcmAudioData? {
        if (!file.exists() || file.length() < 44L) return null
        val bytes = file.readBytes()
        if (bytes.size < 44) return null
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val riff = String(bytes, 0, 4, Charsets.US_ASCII)
        if (riff != "RIFF") return null

        var pos = 12
        var channels = 1
        var sampleRate = DEFAULT_SAMPLE_RATE
        var bitsPerSample = 16
        var dataOffset = -1
        var dataLength = 0

        while (pos + 8 <= bytes.size) {
            val chunkId = String(bytes, pos, 4, Charsets.US_ASCII)
            val chunkLen = bb.getInt(pos + 4).coerceAtLeast(0)
            val bodyStart = pos + 8
            if (chunkId == "fmt " && bodyStart + 16 <= bytes.size) {
                channels = bb.getShort(bodyStart + 2).toInt().coerceAtLeast(1)
                sampleRate = bb.getInt(bodyStart + 4).coerceAtLeast(8000)
                bitsPerSample = bb.getShort(bodyStart + 14).toInt()
            } else if (chunkId == "data") {
                dataOffset = bodyStart
                dataLength = min(chunkLen, bytes.size - bodyStart)
                break
            }
            pos = bodyStart + chunkLen + (chunkLen % 2)
        }

        if (dataOffset < 0 || dataLength <= 0 || bitsPerSample != 16) return null
        val rawShorts = pcmBytesToShorts(bytes.copyOfRange(dataOffset, dataOffset + dataLength))

        // Downmix to mono if stereo
        val monoShorts = if (channels == 2) {
            val monoCount = rawShorts.size / 2
            ShortArray(monoCount) { i ->
                ((rawShorts[i * 2].toInt() + rawShorts[i * 2 + 1].toInt()) / 2).toShort()
            }
        } else {
            rawShorts
        }

        return PcmAudioData(
            samples = monoShorts,
            sampleRate = sampleRate,
            channels = 1
        )
    }

    /**
     * Concatenates multiple WAV files normalized to [targetSampleRate] mono PCM,
     * filling missing scenes with clean silence of their scene duration.
     */
    fun concatSceneWavs(
        sceneFilesAndDurationsMs: List<Pair<File?, Long>>,
        targetSampleRate: Int = DEFAULT_SAMPLE_RATE
    ): ShortArray {
        val out = ByteArrayOutputStream()
        for ((file, fallbackDurationMs) in sceneFilesAndDurationsMs) {
            val loaded = file?.let { readWavFile(it) }
            val mono = if (loaded != null && loaded.samples.isNotEmpty()) {
                resampleRate(loaded.samples, loaded.sampleRate, targetSampleRate)
            } else {
                val silentSamples = ((fallbackDurationMs.coerceAtLeast(1000L) * targetSampleRate) / 1000L).toInt()
                ShortArray(silentSamples)
            }
            out.write(shortsToPcmBytes(mono))
        }
        return pcmBytesToShorts(out.toByteArray())
    }
}
