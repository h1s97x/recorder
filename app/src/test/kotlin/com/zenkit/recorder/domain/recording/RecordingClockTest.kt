package com.zenkit.recorder.domain.recording

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RecordingClockTest {

    @Test
    fun initialState_isIdleAndInactive() {
        val state = RecordingClockState()
        assertEquals(RecorderStatus.IDLE, state.status)
        assertEquals(0L, RecordingClock.elapsed(state, 10_000L))
        assertFalse(RecordingClock.isActive(state))
    }

    @Test
    fun start_thenElapsedCountsForward() {
        val state = RecordingClock.start(1_000L)
        assertEquals(RecorderStatus.RECORDING, state.status)
        assertTrue(RecordingClock.isActive(state))
        assertEquals(0L, RecordingClock.elapsed(state, 1_000L))
        assertEquals(1_500L, RecordingClock.elapsed(state, 2_500L))
    }

    @Test
    fun pause_freezesElapsedTime() {
        val running = RecordingClock.start(1_000L)
        val paused = RecordingClock.pause(running, 3_000L)
        assertEquals(RecorderStatus.PAUSED, paused.status)
        assertTrue(RecordingClock.isActive(paused))
        assertEquals(2_000L, RecordingClock.elapsed(paused, 3_000L))
        assertEquals(2_000L, RecordingClock.elapsed(paused, 99_000L))
    }

    @Test
    fun resume_continuesAccumulating() {
        val paused = RecordingClock.pause(RecordingClock.start(1_000L), 3_000L)
        val resumed = RecordingClock.resume(paused, 10_000L)
        assertEquals(RecorderStatus.RECORDING, resumed.status)
        assertEquals(2_000L, RecordingClock.elapsed(resumed, 10_000L))
        assertEquals(2_750L, RecordingClock.elapsed(resumed, 10_750L))
    }

    @Test
    fun multiplePauseResumeCycles() {
        var state = RecordingClock.start(0L)
        state = RecordingClock.pause(state, 1_000L) // 1000
        state = RecordingClock.resume(state, 5_000L)
        state = RecordingClock.pause(state, 6_500L) // 1000 + 1500 = 2500
        assertEquals(2_500L, RecordingClock.elapsed(state, 8_000L))
        state = RecordingClock.resume(state, 9_000L)
        assertEquals(3_100L, RecordingClock.elapsed(state, 9_600L))
    }

    @Test
    fun stop_returnsIdleWithFinalAccumulatedTime() {
        val paused = RecordingClock.pause(RecordingClock.start(1_000L), 3_000L)
        val resumed = RecordingClock.resume(paused, 10_000L)
        val stopped = RecordingClock.stop(resumed, 11_000L)
        assertEquals(RecorderStatus.IDLE, stopped.status)
        assertFalse(RecordingClock.isActive(stopped))
        assertEquals(3_000L, stopped.accumulatedMs)
        assertEquals(3_000L, RecordingClock.elapsed(stopped, 50_000L))
    }

    @Test
    fun invalidTransitions_areNoOps() {
        val idle = RecordingClockState()
        assertEquals(idle, RecordingClock.pause(idle, 100L))
        assertEquals(idle, RecordingClock.resume(idle, 100L))

        val running = RecordingClock.start(0L)
        assertEquals(running, RecordingClock.resume(running, 500L))
    }

    @Test
    fun doublePause_doesNotAdvanceAccumulatedTime() {
        val once = RecordingClock.pause(RecordingClock.start(0L), 2_000L)
        val twice = RecordingClock.pause(once, 9_000L)
        assertEquals(once, twice)
    }

    @Test
    fun stop_fromIdleOrPausedKeepsElapsedAndResetsSegment() {
        assertEquals(
            RecordingClockState(RecorderStatus.IDLE, 0L, 0L),
            RecordingClock.stop(RecordingClockState(), 5_000L),
        )
        val paused = RecordingClock.pause(RecordingClock.start(1_000L), 4_000L)
        val stopped = RecordingClock.stop(paused, 9_000L)
        assertEquals(RecorderStatus.IDLE, stopped.status)
        assertEquals(3_000L, stopped.accumulatedMs)
        assertEquals(0L, stopped.segmentStartMs)
        assertEquals(3_000L, RecordingClock.elapsed(stopped, 99_000L))
    }

    @Test
    fun startAfterStopBeginsFreshAtZero() {
        val stopped = RecordingClock.stop(RecordingClock.start(0L), 5_000L)
        assertFalse(RecordingClock.isActive(stopped))
        val restarted = RecordingClock.start(10_000L)
        assertEquals(0L, RecordingClock.elapsed(restarted, 10_000L))
        assertEquals(1_200L, RecordingClock.elapsed(restarted, 11_200L))
        assertTrue(RecordingClock.isActive(restarted))
    }

    @Test
    fun elapsed_clampsNegativeSegment() {
        val state = RecordingClock.start(10_000L)
        assertEquals(0L, RecordingClock.elapsed(state, 9_000L))
    }

    @Test
    fun stopTwice_keepsAccumulatedTime() {
        val running = RecordingClock.start(1_000L)
        val stopped = RecordingClock.stop(running, 3_000L)
        val stoppedAgain = RecordingClock.stop(stopped, 9_000L)
        assertEquals(2_000L, stoppedAgain.accumulatedMs)
        assertEquals(2_000L, RecordingClock.elapsed(stoppedAgain, 20_000L))
        assertFalse(RecordingClock.isActive(stoppedAgain))
    }

    @Test
    fun pauseAndResumeAfterStop_areNoOps() {
        val stopped = RecordingClock.stop(RecordingClock.start(0L), 1_000L)
        assertEquals(stopped, RecordingClock.pause(stopped, 2_000L))
        assertEquals(stopped, RecordingClock.resume(stopped, 2_000L))
    }

    @Test
    fun start_resetsAnyPreviousAccumulatedTime() {
        val paused = RecordingClock.pause(RecordingClock.start(0L), 5_000L)
        val stopped = RecordingClock.stop(paused, 8_000L)
        assertEquals(5_000L, stopped.accumulatedMs)
        val restarted = RecordingClock.start(20_000L)
        assertEquals(0L, restarted.accumulatedMs)
        assertEquals(20_000L, restarted.segmentStartMs)
        assertEquals(500L, RecordingClock.elapsed(restarted, 20_500L))
    }

    @Test
    fun elapsed_neverFallsBelowAccumulatedWhenClockJumpsBackwards() {
        val state = RecordingClockState(RecorderStatus.RECORDING, accumulatedMs = 1_500L, segmentStartMs = 10_000L)
        assertEquals(1_500L, RecordingClock.elapsed(state, 9_000L))
        assertEquals(1_750L, RecordingClock.elapsed(state, 10_250L))
    }
}
