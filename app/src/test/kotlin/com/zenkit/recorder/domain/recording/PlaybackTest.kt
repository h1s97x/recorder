package com.zenkit.recorder.domain.recording

import kotlin.test.Test
import kotlin.test.assertEquals

class PlaybackTest {

    @Test
    fun speedCycle_visitsAllOptionsInOrder() {
        val start = PlaybackSpeed.X1
        val next1 = start.next()
        val next2 = next1.next()
        val next3 = next2.next()
        val next4 = next3.next()
        assertEquals(PlaybackSpeed.X1_5, next1)
        assertEquals(PlaybackSpeed.X2, next2)
        assertEquals(PlaybackSpeed.X0_5, next3)
        assertEquals(PlaybackSpeed.X1, next4)
    }

    @Test
    fun speedLabelsAndRatesMatch() {
        assertEquals("0.5×", PlaybackSpeed.X0_5.label)
        assertEquals("1.0×", PlaybackSpeed.X1.label)
        assertEquals("1.5×", PlaybackSpeed.X1_5.label)
        assertEquals("2.0×", PlaybackSpeed.X2.label)
        assertEquals(0.5f, PlaybackSpeed.X0_5.rate)
        assertEquals(2.0f, PlaybackSpeed.X2.rate)
    }

    @Test
    fun speedFromName_resolvesKnownNamesAndFallsBackToNormal() {
        assertEquals(PlaybackSpeed.X2, PlaybackSpeed.fromName("X2"))
        assertEquals(PlaybackSpeed.X0_5, PlaybackSpeed.fromName("X0_5"))
        assertEquals(PlaybackSpeed.X1, PlaybackSpeed.fromName(null))
        assertEquals(PlaybackSpeed.X1, PlaybackSpeed.fromName("unknown"))
    }

    @Test
    fun speedFromName_isCaseSensitiveAndRejectsBlank() {
        assertEquals(PlaybackSpeed.X1, PlaybackSpeed.fromName(""))
        assertEquals(PlaybackSpeed.X1, PlaybackSpeed.fromName(" "))
        assertEquals(PlaybackSpeed.X1, PlaybackSpeed.fromName("x2"))
        assertEquals(PlaybackSpeed.X1, PlaybackSpeed.fromName(" X2"))
    }

    @Test
    fun speedCycle_nextFromEachOptionWrapsCorrectly() {
        assertEquals(PlaybackSpeed.X1, PlaybackSpeed.X0_5.next())
        assertEquals(PlaybackSpeed.X1_5, PlaybackSpeed.X1.next())
        assertEquals(PlaybackSpeed.X2, PlaybackSpeed.X1_5.next())
        assertEquals(PlaybackSpeed.X0_5, PlaybackSpeed.X2.next())
    }

    @Test
    fun clampPosition_boundsToDuration() {
        assertEquals(0L, PlaybackMath.clampPosition(-10L, 5_000L))
        assertEquals(2_500L, PlaybackMath.clampPosition(2_500L, 5_000L))
        assertEquals(5_000L, PlaybackMath.clampPosition(9_000L, 5_000L))
    }

    @Test
    fun clampPosition_zeroOrNegativeDurationGivesZero() {
        assertEquals(0L, PlaybackMath.clampPosition(500L, 0L))
        assertEquals(0L, PlaybackMath.clampPosition(500L, -10L))
        assertEquals(0L, PlaybackMath.clampPosition(-5L, -10L))
    }

    @Test
    fun progress_isClampedFraction() {
        assertEquals(0f, PlaybackMath.progress(0L, 4_000L))
        assertEquals(0.5f, PlaybackMath.progress(2_000L, 4_000L))
        assertEquals(1f, PlaybackMath.progress(9_000L, 4_000L))
        assertEquals(0f, PlaybackMath.progress(1_000L, 0L))
        assertEquals(0f, PlaybackMath.progress(-1_000L, 4_000L))
    }

    @Test
    fun positionForProgress_mapsAndClamps() {
        assertEquals(0L, PlaybackMath.positionForProgress(0f, 4_000L))
        assertEquals(2_000L, PlaybackMath.positionForProgress(0.5f, 4_000L))
        assertEquals(4_000L, PlaybackMath.positionForProgress(1f, 4_000L))
        assertEquals(4_000L, PlaybackMath.positionForProgress(1.7f, 4_000L))
        assertEquals(0L, PlaybackMath.positionForProgress(-0.3f, 4_000L))
        assertEquals(0L, PlaybackMath.positionForProgress(0.5f, 0L))
    }

    @Test
    fun positionForProgress_handlesNonFiniteAndNonPositiveInput() {
        assertEquals(0L, PlaybackMath.positionForProgress(Float.NaN, 4_000L))
        assertEquals(4_000L, PlaybackMath.positionForProgress(Float.POSITIVE_INFINITY, 4_000L))
        assertEquals(0L, PlaybackMath.positionForProgress(Float.NEGATIVE_INFINITY, 4_000L))
        assertEquals(0L, PlaybackMath.positionForProgress(0.5f, -10L))
    }

    @Test
    fun progress_handlesNegativeDurationAndZeroInputs() {
        assertEquals(0f, PlaybackMath.progress(1_000L, -10L))
        assertEquals(0f, PlaybackMath.progress(0L, 0L))
    }

    @Test
    fun progressAndPositionRoundTrip() {
        val duration = 123_456L
        val position = 61_728L
        val progress = PlaybackMath.progress(position, duration)
        val back = PlaybackMath.positionForProgress(progress, duration)
        assertEquals(position.toFloat(), back.toFloat(), absoluteTolerance = 2f)
    }

    @Test
    fun positionForProgress_neverExceedsDurationForTinyRanges() {
        assertEquals(0L, PlaybackMath.positionForProgress(0.5f, 1L))
        assertEquals(1L, PlaybackMath.positionForProgress(1f, 1L))
        assertEquals(9L, PlaybackMath.positionForProgress(0.999f, 10L))
    }

    @Test
    fun speedFromName_resolvesEveryDeclaredEntry() {
        for (speed in PlaybackSpeed.entries) {
            assertEquals(speed, PlaybackSpeed.fromName(speed.name))
        }
    }

    @Test
    fun speedEntries_areOrderedFromSlowestToFastest() {
        assertEquals(listOf(0.5f, 1.0f, 1.5f, 2.0f), PlaybackSpeed.entries.map { it.rate })
        assertEquals(PlaybackSpeed.entries.size, PlaybackSpeed.entries.map { it.label }.toSet().size)
    }

    @Test
    fun progressAndClamp_handleExtremePositions() {
        assertEquals(1f, PlaybackMath.progress(Long.MAX_VALUE, 4_000L))
        assertEquals(0f, PlaybackMath.progress(Long.MIN_VALUE, 4_000L))
        assertEquals(4_000L, PlaybackMath.clampPosition(Long.MAX_VALUE, 4_000L))
        assertEquals(0L, PlaybackMath.clampPosition(Long.MIN_VALUE, 4_000L))
    }

    @Test
    fun positionForProgress_clampsToBoundsForLongDurations() {
        val hour = 3_600_000L
        assertEquals(0L, PlaybackMath.positionForProgress(0f, hour))
        assertEquals(1_800_000L, PlaybackMath.positionForProgress(0.5f, hour))
        assertEquals(hour, PlaybackMath.positionForProgress(1f, hour))
        assertEquals(1L, PlaybackMath.positionForProgress(0.5f, 3L))
    }

    @Test
    fun progressForX_mapsTouchOffsetToClampedFraction() {
        assertEquals(0.5f, PlaybackMath.progressForX(50f, 100f))
        assertEquals(0f, PlaybackMath.progressForX(-20f, 100f))
        assertEquals(1f, PlaybackMath.progressForX(150f, 100f))
        assertEquals(0f, PlaybackMath.progressForX(50f, 0f))
        assertEquals(0f, PlaybackMath.progressForX(50f, -10f))
        assertEquals(0f, PlaybackMath.progressForX(Float.NaN, 100f))
        assertEquals(0f, PlaybackMath.progressForX(50f, Float.NaN))
        assertEquals(1f, PlaybackMath.progressForX(Float.POSITIVE_INFINITY, 100f))
    }
}
