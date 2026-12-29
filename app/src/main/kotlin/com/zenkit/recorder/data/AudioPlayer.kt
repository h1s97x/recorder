package com.zenkit.recorder.data

/** Thin abstraction over MediaPlayer used by the player ViewModel. */
interface AudioPlayer {
    var onCompletion: (() -> Unit)?

    /** Invoked when playback was paused because another app took audio focus or audio turned noisy. */
    var onFocusPaused: (() -> Unit)?

    /** Invoked when playback resumed automatically after a transient audio focus loss. */
    var onFocusResumed: (() -> Unit)?

    fun load(path: String)

    /** Starts playback. Returns false when audio focus was denied or the player is not ready. */
    fun play(): Boolean
    fun pause()
    fun seekTo(positionMs: Long)
    fun setSpeed(rate: Float)
    fun currentPositionMs(): Long
    fun durationMs(): Long
    fun release()
}
