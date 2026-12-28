package com.zenkit.recorder.data

/** Thin abstraction over MediaPlayer used by the player ViewModel. */
interface AudioPlayer {
    var onCompletion: (() -> Unit)?

    fun load(path: String)
    fun play()
    fun pause()
    fun seekTo(positionMs: Long)
    fun setSpeed(rate: Float)
    fun currentPositionMs(): Long
    fun durationMs(): Long
    fun release()
}
