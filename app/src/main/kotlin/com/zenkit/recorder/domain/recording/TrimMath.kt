package com.zenkit.recorder.domain.recording

enum class TrimError { TOO_SHORT, UNSUPPORTED_FORMAT, NOT_FOUND, FAILED }

sealed interface TrimResult {
    data class Success(val recording: Recording) : TrimResult
    data class Invalid(val error: TrimError) : TrimResult
    data object Failed : TrimResult
}

/** Selection maths for trimming: clamping to the track, enforcing a minimum length. */
object TrimMath {
    const val MIN_TRIM_DURATION_MS = 1_000L

    data class Selection(val startMs: Long, val endMs: Long) {
        val durationMs: Long get() = endMs - startMs
    }

    fun normalize(startMs: Long, endMs: Long, durationMs: Long): Selection {
        val duration = durationMs.coerceAtLeast(0L)
        val a = startMs.coerceIn(0L, duration)
        val b = endMs.coerceIn(0L, duration)
        return Selection(minOf(a, b), maxOf(a, b))
    }

    /**
     * Clamps a range to the track and widens it to at least [minSpanMs] by pushing the end handle
     * (or, near the track end, the start handle) so a selection can never collapse to nothing.
     */
    fun adjustRange(
        startMs: Long,
        endMs: Long,
        durationMs: Long,
        minSpanMs: Long = MIN_TRIM_DURATION_MS,
    ): Selection {
        val duration = durationMs.coerceAtLeast(0L)
        if (duration <= 0L) return Selection(0L, 0L)
        val minSpan = minSpanMs.coerceAtLeast(0L).coerceAtMost(duration)
        val base = normalize(startMs, endMs, duration)
        var start = base.startMs
        var end = base.endMs
        if (end - start < minSpan) {
            if (start + minSpan <= duration) {
                end = start + minSpan
            } else {
                end = duration
                start = (end - minSpan).coerceAtLeast(0L)
            }
        }
        return Selection(start, end)
    }

    /** True when the selection is a valid trim request for a track of [durationMs]. */
    fun isTrimmable(startMs: Long, endMs: Long, durationMs: Long): Boolean {
        if (durationMs < MIN_TRIM_DURATION_MS) return false
        val selection = normalize(startMs, endMs, durationMs)
        return selection.endMs <= durationMs && selection.durationMs >= MIN_TRIM_DURATION_MS
    }
}
