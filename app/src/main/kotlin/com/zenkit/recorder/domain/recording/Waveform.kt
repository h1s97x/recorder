package com.zenkit.recorder.domain.recording

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Amplitude normalisation, a bounded sliding window and compact waveform persistence helpers. */
object Waveform {
    const val DEFAULT_CAPACITY = 64
    const val MAX_AMPLITUDE = 32767
    const val MIN_VISIBLE_LEVEL = 0.04f
    const val ENCODED_SCALE = 1000

    /**
     * Maps a MediaRecorder maxAmplitude sample (0..32767) to a 0..1 visual level.
     * Uses a square-root curve so quiet speech stays visible, and any non-zero sample keeps
     * at least [MIN_VISIBLE_LEVEL] so silence and speech are distinguishable.
     */
    fun normalize(amplitude: Int, maxAmplitude: Int = MAX_AMPLITUDE): Float {
        if (amplitude <= 0 || maxAmplitude <= 0) return 0f
        val ratio = (amplitude.toFloat() / maxAmplitude.toFloat()).coerceIn(0f, 1f)
        if (ratio <= 0f) return 0f
        return sqrt(ratio).coerceIn(MIN_VISIBLE_LEVEL, 1f)
    }

    /** Appends one clamped level, dropping the oldest samples beyond [capacity]. */
    fun append(samples: List<Float>, level: Float, capacity: Int = DEFAULT_CAPACITY): List<Float> {
        require(capacity > 0) { "capacity must be positive" }
        val clamped = clampLevel(level)
        if (samples.size >= capacity) {
            return samples.drop(samples.size - capacity + 1) + clamped
        }
        return samples + clamped
    }

    fun appendAll(samples: List<Float>, newSamples: List<Float>, capacity: Int = DEFAULT_CAPACITY): List<Float> {
        require(capacity > 0) { "capacity must be positive" }
        val merged = samples + newSamples.map(::clampLevel)
        return if (merged.size > capacity) merged.drop(merged.size - capacity) else merged
    }

    /**
     * Reduces [samples] to [buckets] peaks (the maximum level of each bucket) so a long recording
     * keeps its loud moments when drawn as a fixed number of bars. Shorter input is clamped as-is.
     */
    fun downsample(samples: List<Float>, buckets: Int = DEFAULT_CAPACITY): List<Float> {
        require(buckets > 0) { "buckets must be positive" }
        if (samples.isEmpty()) return emptyList()
        val size = samples.size
        if (size <= buckets) return samples.map(::clampLevel)
        val result = ArrayList<Float>(buckets)
        for (i in 0 until buckets) {
            val start = (i.toLong() * size / buckets).toInt()
            val end = maxOf(start + 1, ((i + 1).toLong() * size / buckets).toInt()).coerceAtMost(size)
            var peak = 0f
            for (j in start until end) {
                val level = clampLevel(samples[j])
                if (level > peak) peak = level
            }
            result += peak
        }
        return result
    }

    /**
     * Returns the buckets covering `[startMs, endMs]` of a [durationMs] recording, so a trimmed
     * copy keeps a waveform that matches its content. Empty input or unknown duration yields empty.
     */
    fun sliceRange(samples: List<Float>, startMs: Long, endMs: Long, durationMs: Long): List<Float> {
        if (samples.isEmpty() || durationMs <= 0L) return emptyList()
        val size = samples.size
        val startFraction = startMs.coerceIn(0L, durationMs).toFloat() / durationMs
        val endFraction = endMs.coerceIn(0L, durationMs).toFloat() / durationMs
        val startIndex = (startFraction * size).toInt().coerceIn(0, size - 1)
        val endIndex = ceil(endFraction * size).toInt().coerceIn(startIndex + 1, size)
        return downsample(samples.subList(startIndex, endIndex), DEFAULT_CAPACITY)
    }

    /** Encodes levels as per-mille integers joined by commas, e.g. `"12,340,1000"`. */
    fun encode(samples: List<Float>): String = samples.joinToString(",") { level ->
        (clampLevel(level) * ENCODED_SCALE).roundToInt().coerceIn(0, ENCODED_SCALE).toString()
    }

    /**
     * Decodes [encode] output. Blank text, or text with no usable numbers, returns null; extra
     * buckets beyond [buckets] are downsampled, and out-of-range numbers are clamped.
     */
    fun decode(text: String?, buckets: Int = DEFAULT_CAPACITY): List<Float>? {
        require(buckets > 0) { "buckets must be positive" }
        if (text.isNullOrBlank()) return null
        val levels = text
            .split(',', '\n', '\r', ' ', '\t')
            .mapNotNull { token ->
                token.trim().toIntOrNull()?.let { (it.coerceIn(0, ENCODED_SCALE).toFloat() / ENCODED_SCALE) }
            }
        if (levels.isEmpty()) return null
        return if (levels.size > buckets) downsample(levels, buckets) else levels
    }

    /**
     * Deterministic stand-in pattern for recordings without a saved waveform sidecar (imported
     * audio or recordings made before waveforms were persisted). It is not derived from the audio.
     */
    fun placeholder(seed: String, buckets: Int = DEFAULT_CAPACITY): List<Float> {
        require(buckets > 0) { "buckets must be positive" }
        val phase = ((seed.hashCode() and 0x7fffffff) % 628) / 100.0
        return List(buckets) { i ->
            val primary = sin(phase + i * 0.42)
            val secondary = sin(phase * 0.5 + i * 0.17)
            val combined = abs(primary * 0.65 + secondary * 0.35)
            (0.10 + combined * 0.80).coerceIn(0.0, 1.0).toFloat()
        }
    }

    private fun clampLevel(level: Float): Float = if (level.isNaN()) 0f else level.coerceIn(0f, 1f)
}
