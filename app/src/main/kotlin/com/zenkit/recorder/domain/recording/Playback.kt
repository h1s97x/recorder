package com.zenkit.recorder.domain.recording

/** Playback speed options, cycled by the player's speed button. */
enum class PlaybackSpeed(val rate: Float, val label: String) {
    X0_5(0.5f, "0.5×"),
    X1(1.0f, "1.0×"),
    X1_5(1.5f, "1.5×"),
    X2(2.0f, "2.0×");

    fun next(): PlaybackSpeed {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }

    companion object {
        /** Looks up a persisted speed by its enum name, falling back to 1.0× when absent or unknown. */
        fun fromName(name: String?): PlaybackSpeed = entries.firstOrNull { it.name == name } ?: X1
    }
}

object PlaybackMath {
    fun clampPosition(positionMs: Long, durationMs: Long): Long {
        val max = durationMs.coerceAtLeast(0L)
        return positionMs.coerceIn(0L, max)
    }

    fun progress(positionMs: Long, durationMs: Long): Float {
        if (durationMs <= 0L) return 0f
        return (clampPosition(positionMs, durationMs).toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    }

    fun positionForProgress(progress: Float, durationMs: Long): Long {
        if (durationMs <= 0L) return 0L
        return (progress.coerceIn(0f, 1f) * durationMs.toFloat()).toLong().coerceIn(0L, durationMs)
    }

    /** Maps a horizontal touch offset [x] inside a track [width] wide to a 0..1 progress fraction. */
    fun progressForX(x: Float, width: Float): Float {
        if (width <= 0f || width.isNaN() || x.isNaN()) return 0f
        return (x / width).coerceIn(0f, 1f)
    }

    /**
     * Left scroll offset (px) that keeps [progress] centred in a viewport showing [viewportWidth]
     * of a scrollable track [contentWidth] wide, clamped to the scrollable range. Returns 0 when the
     * geometry is invalid or the whole track fits in the viewport.
     */
    fun scrollOffsetForProgress(progress: Float, contentWidth: Float, viewportWidth: Float): Float {
        if (contentWidth <= 0f || contentWidth.isNaN() || viewportWidth <= 0f || viewportWidth.isNaN()) return 0f
        if (progress.isNaN()) return 0f
        val maxOffset = (contentWidth - viewportWidth).coerceAtLeast(0f)
        val centre = progress.coerceIn(0f, 1f) * contentWidth - viewportWidth / 2f
        return centre.coerceIn(0f, maxOffset)
    }
}
