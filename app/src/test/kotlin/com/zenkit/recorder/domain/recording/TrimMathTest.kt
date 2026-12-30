package com.zenkit.recorder.domain.recording

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TrimMathTest {

    @Test
    fun normalize_clampsToTrackAndOrdersEndpoints() {
        assertEquals(TrimMath.Selection(0L, 5_000L), TrimMath.normalize(-200L, 5_000L, 5_000L))
        assertEquals(TrimMath.Selection(1_000L, 4_000L), TrimMath.normalize(4_000L, 1_000L, 5_000L))
        assertEquals(TrimMath.Selection(0L, 0L), TrimMath.normalize(1_000L, 2_000L, -10L))
        assertEquals(TrimMath.Selection(9_000L, 9_000L), TrimMath.normalize(9_000L, 12_000L, 9_000L))
    }

    @Test
    fun adjustRange_leavesValidRangeUntouched() {
        val selection = TrimMath.adjustRange(1_000L, 4_000L, 10_000L)
        assertEquals(TrimMath.Selection(1_000L, 4_000L), selection)
        assertEquals(3_000L, selection.durationMs)
    }

    @Test
    fun adjustRange_widensEndWhenSelectionIsTooShort() {
        val selection = TrimMath.adjustRange(2_000L, 2_200L, 10_000L)
        assertEquals(TrimMath.Selection(2_000L, 3_000L), selection)
    }

    @Test
    fun adjustRange_pushesStartBackNearTrackEnd() {
        val selection = TrimMath.adjustRange(9_600L, 9_800L, 10_000L)
        assertEquals(TrimMath.Selection(9_000L, 10_000L), selection)
    }

    @Test
    fun adjustRange_capsMinimumSpanToShortTrack() {
        assertEquals(TrimMath.Selection(0L, 600L), TrimMath.adjustRange(0L, 600L, 600L))
        assertEquals(TrimMath.Selection(0L, 0L), TrimMath.adjustRange(0L, 0L, 0L))
    }

    @Test
    fun adjustRange_honoursCustomMinimumSpan() {
        val selection = TrimMath.adjustRange(1_000L, 1_100L, 10_000L, minSpanMs = 2_500L)
        assertEquals(TrimMath.Selection(1_000L, 3_500L), selection)
    }

    @Test
    fun isTrimmable_requiresMinimumLengthAndDuration() {
        assertTrue(TrimMath.isTrimmable(0L, 10_000L, 10_000L))
        assertTrue(TrimMath.isTrimmable(1_000L, 2_000L, 10_000L), "exactly one second is allowed")
        assertTrue(TrimMath.isTrimmable(2_000L, 1_000L, 10_000L), "reversed endpoints are normalised")
        assertFalse(TrimMath.isTrimmable(0L, 999L, 10_000L))
        assertFalse(TrimMath.isTrimmable(0L, 900L, 900L), "the whole track is shorter than the minimum")
        assertFalse(TrimMath.isTrimmable(0L, 0L, 0L))
        assertFalse(TrimMath.isTrimmable(0L, 1_000L, -1L))
    }
}
