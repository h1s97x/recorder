package com.zenkit.recorder.domain.recording

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class RecordingMarkersTest {

    @Test
    fun add_insertsInSortedOrderAndClampsNegatives() {
        assertEquals(listOf(1_000L, 3_000L, 5_000L), RecordingMarkers.add(listOf(1_000L, 5_000L), 3_000L))
        assertEquals(listOf(0L, 2_000L), RecordingMarkers.add(listOf(2_000L), -50L))
        assertEquals(listOf(1_000L), RecordingMarkers.add(emptyList(), 1_000L))
    }

    @Test
    fun add_duplicateReturnsSameInstance() {
        val markers = listOf(1_000L, 2_000L)
        assertSame(markers, RecordingMarkers.add(markers, 2_000L))
        val zeros = listOf(0L)
        assertSame(zeros, RecordingMarkers.add(zeros, -10L))
    }

    @Test
    fun encode_filtersNegativesDedupesAndSorts() {
        assertEquals("100,2000,3000", RecordingMarkers.encode(listOf(3_000L, 100L, 2_000L, 100L, -5L)))
        assertEquals("", RecordingMarkers.encode(emptyList()))
        assertEquals("", RecordingMarkers.encode(listOf(-1L)))
    }

    @Test
    fun decode_parsesSeparatorsAndIgnoresInvalidOrNegativeTokens() {
        assertEquals(
            listOf(250L, 1_000L, 9_000L),
            RecordingMarkers.decode(" 9000,1000\n250,\r\nabc,-7,1000 "),
        )
        assertEquals(emptyList(), RecordingMarkers.decode(null))
        assertEquals(emptyList(), RecordingMarkers.decode("   "))
        assertEquals(emptyList(), RecordingMarkers.decode(",,,"))
        assertEquals(emptyList(), RecordingMarkers.decode("abc"))
    }

    @Test
    fun encodeDecodeRoundTrip() {
        val markers = listOf(0L, 1_500L, 42_000L)
        assertEquals(markers, RecordingMarkers.decode(RecordingMarkers.encode(markers)))
    }

    @Test
    fun shift_movesMarkersAndDropsNegatives() {
        assertEquals(listOf(500L, 2_500L), RecordingMarkers.shift(listOf(1_500L, 3_500L), -1_000L))
        assertEquals(listOf(1_500L, 3_500L), RecordingMarkers.shift(listOf(500L, 2_500L), 1_000L))
        assertEquals(listOf(1_000L), RecordingMarkers.shift(listOf(0L, 500L, 2_000L), -1_000L))
        assertEquals(emptyList<Long>(), RecordingMarkers.shift(emptyList(), 1_000L))
    }

    @Test
    fun within_keepsMarkersInsideRangeAndRebasesToZero() {
        val markers = listOf(500L, 2_000L, 4_000L, 6_000L)
        assertEquals(listOf(0L, 2_000L, 4_000L), RecordingMarkers.within(markers, 2_000L, 6_000L))
        assertEquals(listOf(0L, 1_500L, 3_500L), RecordingMarkers.within(markers, 500L, 4_000L))
        assertEquals(emptyList(), RecordingMarkers.within(markers, 7_000L, 9_000L))
    }

    @Test
    fun within_dedupesDuplicatesCreatedByOverlap() {
        val markers = listOf(1_000L, 3_000L, 5_000L)
        assertEquals(listOf(0L, 2_000L, 4_000L), RecordingMarkers.within(markers, 1_000L, 5_000L))
        assertEquals(listOf(0L, 4_000L), RecordingMarkers.within(listOf(1_000L, 1_000L, 5_000L), 1_000L, 5_000L))
        assertTrue(RecordingMarkers.within(listOf(1_000L), 1_000L, 1_000L).single() == 0L)
    }
}
