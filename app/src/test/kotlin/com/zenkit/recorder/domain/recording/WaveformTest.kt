package com.zenkit.recorder.domain.recording

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class WaveformTest {

    @Test
    fun normalize_zeroAndNegativeAmplitudeGiveZero() {
        assertEquals(0f, Waveform.normalize(0))
        assertEquals(0f, Waveform.normalize(-5))
        assertEquals(0f, Waveform.normalize(100, maxAmplitude = 0))
    }

    @Test
    fun normalize_fullScaleIsOne() {
        assertEquals(1f, Waveform.normalize(Waveform.MAX_AMPLITUDE))
        assertEquals(1f, Waveform.normalize(100_000))
    }

    @Test
    fun normalize_usesSquareRootCurve() {
        // 8192 / 32767 ≈ 0.25 → sqrt ≈ 0.5
        assertEquals(0.5f, Waveform.normalize(8192), absoluteTolerance = 0.01f)
        // 2048 / 32767 ≈ 0.0625 → sqrt ≈ 0.25
        assertEquals(0.25f, Waveform.normalize(2048), absoluteTolerance = 0.01f)
    }

    @Test
    fun normalize_tinySignalKeepsMinimumVisibleLevel() {
        assertEquals(Waveform.MIN_VISIBLE_LEVEL, Waveform.normalize(1))
        assertTrue(Waveform.normalize(1) > 0f)
    }

    @Test
    fun normalize_respectsCustomMaxAmplitude() {
        assertEquals(0.5f, Waveform.normalize(25, maxAmplitude = 100), absoluteTolerance = 0.001f)
    }

    @Test
    fun append_keepsAllSamplesBelowCapacity() {
        var samples = emptyList<Float>()
        samples = Waveform.append(samples, 0.2f, capacity = 3)
        samples = Waveform.append(samples, 0.4f, capacity = 3)
        assertEquals(listOf(0.2f, 0.4f), samples)
    }

    @Test
    fun append_dropsOldestWhenAtCapacity() {
        var samples = listOf(0.1f, 0.2f, 0.3f)
        samples = Waveform.append(samples, 0.4f, capacity = 3)
        assertEquals(listOf(0.2f, 0.3f, 0.4f), samples)
    }

    @Test
    fun append_clampsLevelToUnitRange() {
        assertEquals(listOf(0f, 1f), Waveform.appendAll(emptyList(), listOf(-2f, 5f), capacity = 8))
        assertEquals(listOf(1f), Waveform.append(emptyList(), 3f, capacity = 4))
    }

    @Test
    fun appendAll_trimsFrontOverflow() {
        val merged = Waveform.appendAll(listOf(0.1f, 0.2f), listOf(0.3f, 0.4f, 0.5f), capacity = 4)
        assertEquals(listOf(0.2f, 0.3f, 0.4f, 0.5f), merged)
    }

    @Test
    fun append_whenListExceedsCapacityKeepsOnlyNewest() {
        val overflowing = listOf(0.1f, 0.2f, 0.3f, 0.4f, 0.5f)
        assertEquals(listOf(0.4f, 0.5f, 0.9f), Waveform.append(overflowing, 0.9f, capacity = 3))
        assertEquals(listOf(0.9f), Waveform.append(overflowing, 0.9f, capacity = 1))
    }

    @Test
    fun append_treatsNaNAsSilenceAndClampsInfinities() {
        assertEquals(listOf(0f), Waveform.append(emptyList(), Float.NaN, capacity = 2))
        assertEquals(listOf(1f), Waveform.append(emptyList(), Float.POSITIVE_INFINITY, capacity = 2))
        assertEquals(listOf(0f), Waveform.append(emptyList(), Float.NEGATIVE_INFINITY, capacity = 2))
        assertEquals(
            listOf(0f, 1f),
            Waveform.appendAll(emptyList(), listOf(Float.NaN, Float.POSITIVE_INFINITY), capacity = 4),
        )
    }

    @Test
    fun appendAll_newSamplesLargerThanCapacityKeepsNewest() {
        assertEquals(
            listOf(0.3f, 0.4f, 0.5f),
            Waveform.appendAll(listOf(0.1f), listOf(0.2f, 0.3f, 0.4f, 0.5f), capacity = 3),
        )
        assertEquals(listOf(0.3f), Waveform.appendAll(emptyList(), listOf(0.1f, 0.2f, 0.3f), capacity = 1))
    }

    @Test
    fun appendAll_emptyInputPreservesExistingSamples() {
        val existing = listOf(0.1f, 0.2f)
        assertEquals(existing, Waveform.appendAll(existing, emptyList(), capacity = 4))
        assertEquals(existing, Waveform.appendAll(existing, emptyList(), capacity = 2))
    }

    @Test
    fun append_requiresPositiveCapacity() {
        assertFailsWith<IllegalArgumentException> { Waveform.append(emptyList(), 0.5f, capacity = 0) }
        assertFailsWith<IllegalArgumentException> { Waveform.appendAll(emptyList(), listOf(0.5f), capacity = -1) }
    }

    @Test
    fun defaultCapacity_is64() {
        var samples = emptyList<Float>()
        repeat(100) { samples = Waveform.append(samples, 0.5f) }
        assertEquals(Waveform.DEFAULT_CAPACITY, samples.size)
    }
}
