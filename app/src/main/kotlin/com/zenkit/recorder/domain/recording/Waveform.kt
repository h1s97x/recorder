package com.zenkit.recorder.domain.recording

import kotlin.math.sqrt

/** Amplitude normalisation and a bounded sliding window for the live waveform. */
object Waveform {
    const val DEFAULT_CAPACITY = 64
    const val MAX_AMPLITUDE = 32767
    const val MIN_VISIBLE_LEVEL = 0.04f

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

    private fun clampLevel(level: Float): Float = if (level.isNaN()) 0f else level.coerceIn(0f, 1f)
}
