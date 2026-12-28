package com.zenkit.recorder.domain.recording

enum class RecorderStatus { IDLE, RECORDING, PAUSED }

/**
 * Monotonic stopwatch for recording elapsed time. [segmentStartMs] / [nowMs] must come from the
 * same monotonic clock (e.g. `SystemClock.elapsedRealtime()`), never wall-clock time.
 */
data class RecordingClockState(
    val status: RecorderStatus = RecorderStatus.IDLE,
    val accumulatedMs: Long = 0L,
    val segmentStartMs: Long = 0L,
)

object RecordingClock {
    fun start(nowMs: Long): RecordingClockState =
        RecordingClockState(status = RecorderStatus.RECORDING, accumulatedMs = 0L, segmentStartMs = nowMs)

    fun pause(state: RecordingClockState, nowMs: Long): RecordingClockState {
        if (state.status != RecorderStatus.RECORDING) return state
        return RecordingClockState(
            status = RecorderStatus.PAUSED,
            accumulatedMs = elapsed(state, nowMs),
            segmentStartMs = state.segmentStartMs,
        )
    }

    fun resume(state: RecordingClockState, nowMs: Long): RecordingClockState {
        if (state.status != RecorderStatus.PAUSED) return state
        return RecordingClockState(
            status = RecorderStatus.RECORDING,
            accumulatedMs = state.accumulatedMs,
            segmentStartMs = nowMs,
        )
    }

    fun stop(state: RecordingClockState, nowMs: Long): RecordingClockState =
        RecordingClockState(status = RecorderStatus.IDLE, accumulatedMs = elapsed(state, nowMs), segmentStartMs = 0L)

    fun elapsed(state: RecordingClockState, nowMs: Long): Long = when (state.status) {
        RecorderStatus.RECORDING -> state.accumulatedMs + (nowMs - state.segmentStartMs).coerceAtLeast(0L)
        RecorderStatus.PAUSED, RecorderStatus.IDLE -> state.accumulatedMs
    }

    fun isActive(state: RecordingClockState): Boolean = state.status != RecorderStatus.IDLE
}
