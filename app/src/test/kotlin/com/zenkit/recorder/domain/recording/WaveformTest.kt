package com.zenkit.recorder.domain.recording

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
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

    @Test
    fun downsample_emptyInputStaysEmpty() {
        assertEquals(emptyList(), Waveform.downsample(emptyList(), buckets = 4))
    }

    @Test
    fun downsample_shorterInputIsClampedAsIs() {
        assertEquals(
            listOf(0f, 0.5f, 0f, 1f),
            Waveform.downsample(listOf(-1f, 0.5f, Float.NaN, 2f), buckets = 4),
        )
    }

    @Test
    fun downsample_takesPeakOfEachBucket() {
        val samples = listOf(0.1f, 0.9f, 0.2f, 0.3f, 1.0f, 0.0f, 0.3f, 0.4f)
        assertEquals(listOf(0.9f, 0.3f, 1.0f, 0.4f), Waveform.downsample(samples, buckets = 4))
    }

    @Test
    fun downsample_producesExactBucketCountAndKeepsTail() {
        val samples = List(10) { 0.1f }
        val result = Waveform.downsample(samples, buckets = 3)
        assertEquals(3, result.size)
        val withTail = samples.toMutableList().apply { this[9] = 0.95f }
        assertEquals(0.95f, Waveform.downsample(withTail, buckets = 3).last())
    }

    @Test
    fun downsample_requiresPositiveBuckets() {
        assertFailsWith<IllegalArgumentException> { Waveform.downsample(listOf(0.5f), buckets = 0) }
    }

    @Test
    fun encode_writesPerMilleIntegersAndClamps() {
        assertEquals(
            "0,123,1000,1000,0,0",
            Waveform.encode(listOf(0f, 0.1234f, 1f, 1.5f, -1f, Float.NaN)),
        )
    }

    @Test
    fun decode_roundTripsEncodedLevels() {
        val levels = listOf(0f, 0.04f, 0.5f, 0.876f, 1f)
        val decoded = Waveform.decode(Waveform.encode(levels))
        assertEquals(levels.size, decoded?.size)
        levels.forEachIndexed { index, level ->
            assertEquals(level, decoded!![index], absoluteTolerance = 0.001f)
        }
    }

    @Test
    fun decode_rejectsBlankAndGarbage() {
        assertNull(Waveform.decode(null))
        assertNull(Waveform.decode(""))
        assertNull(Waveform.decode("   \n "))
        assertNull(Waveform.decode("a,b"))
        assertNull(Waveform.decode(",,,"))
    }

    @Test
    fun decode_toleratesWhitespaceAndClampsNumbers() {
        assertEquals(listOf(1f, 0f, 0.5f), Waveform.decode(" 1500 , -20 ,\n500 "))
    }

    @Test
    fun decode_downsamplesInputLargerThanBuckets() {
        val decoded = Waveform.decode("100,900,200,400", buckets = 2)
        assertEquals(listOf(0.9f, 0.4f), decoded)
    }

    @Test
    fun placeholder_isDeterministicAndStaysInUnitRange() {
        val first = Waveform.placeholder("录音一.m4a")
        val second = Waveform.placeholder("录音一.m4a")
        assertEquals(first, second)
        assertEquals(Waveform.DEFAULT_CAPACITY, first.size)
        assertTrue(first.all { it in 0.10f..0.90f })
        assertEquals(8, Waveform.placeholder("录音一.m4a", buckets = 8).size)
    }

    @Test
    fun placeholder_variesWithSeed() {
        assertNotEquals(Waveform.placeholder("录音一.m4a"), Waveform.placeholder("录音二.m4a"))
        assertFailsWith<IllegalArgumentException> { Waveform.placeholder("seed", buckets = 0) }
    }

    @Test
    fun sliceRange_returnsEmptyForEmptyInputOrUnknownDuration() {
        assertEquals(emptyList(), Waveform.sliceRange(emptyList(), 0L, 1_000L, 10_000L))
        assertEquals(emptyList(), Waveform.sliceRange(listOf(0.5f), 0L, 1_000L, 0L))
        assertEquals(emptyList(), Waveform.sliceRange(listOf(0.5f), 0L, 1_000L, -5L))
    }

    @Test
    fun sliceRange_fullRangeKeepsAllSamples() {
        val samples = listOf(0.1f, 0.2f, 0.3f, 0.4f)
        assertEquals(samples, Waveform.sliceRange(samples, 0L, 4_000L, 4_000L))
    }

    @Test
    fun sliceRange_middleSelectionKeepsMatchingBuckets() {
        val samples = listOf(0.1f, 0.2f, 0.3f, 0.4f)
        assertEquals(listOf(0.2f, 0.3f), Waveform.sliceRange(samples, 1_000L, 3_000L, 4_000L))
        assertEquals(listOf(0.4f), Waveform.sliceRange(samples, 3_000L, 4_000L, 4_000L))
    }

    @Test
    fun sliceRange_clampsOutOfRangeAndNeverReturnsEmpty() {
        val samples = listOf(0.2f, 0.6f, 0.8f)
        assertEquals(samples, Waveform.sliceRange(samples, -1_000L, 99_000L, 3_000L))
        assertEquals(listOf(0.2f), Waveform.sliceRange(samples, 0L, 0L, 3_000L))
    }

    @Test
    fun sliceRange_downsamplesLongSlicesToDefaultCapacity() {
        val samples = List(500) { (it % 100) / 100f }
        val sliced = Waveform.sliceRange(samples, 50_000L, 150_000L, 500_000L)
        assertEquals(Waveform.DEFAULT_CAPACITY, sliced.size)
        assertTrue(sliced.all { it in 0f..0.99f })
    }
}
