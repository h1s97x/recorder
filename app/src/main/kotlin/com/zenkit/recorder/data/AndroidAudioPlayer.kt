package com.zenkit.recorder.data

import android.media.MediaPlayer

/** MediaPlayer implementation. All calls are expected on the main thread. */
class AndroidAudioPlayer : AudioPlayer {

    private var player: MediaPlayer? = null

    override var onCompletion: (() -> Unit)? = null

    override fun load(path: String) {
        releaseInternal()
        val mp = MediaPlayer()
        try {
            mp.setDataSource(path)
            mp.prepare()
            mp.setOnCompletionListener { onCompletion?.invoke() }
        } catch (t: Throwable) {
            runCatching { mp.release() }
            throw t
        }
        player = mp
    }

    override fun play() {
        player?.start()
    }

    override fun pause() {
        val mp = player ?: return
        runCatching { if (mp.isPlaying) mp.pause() }
    }

    override fun seekTo(positionMs: Long) {
        player?.seekTo(positionMs.coerceAtLeast(0L).toInt())
    }

    override fun setSpeed(rate: Float) {
        val mp = player ?: return
        runCatching {
            val wasPlaying = mp.isPlaying
            mp.playbackParams = mp.playbackParams.setSpeed(rate)
            // Setting playbackParams may start playback on some devices; preserve the paused state.
            if (!wasPlaying) mp.pause()
        }
    }

    override fun currentPositionMs(): Long = runCatching { player?.currentPosition?.toLong() ?: 0L }.getOrDefault(0L)

    override fun durationMs(): Long = runCatching { player?.duration?.toLong() ?: 0L }.getOrDefault(0L)

    override fun release() {
        releaseInternal()
    }

    private fun releaseInternal() {
        val mp = player
        player = null
        runCatching { mp?.setOnCompletionListener(null) }
        runCatching { mp?.reset() }
        runCatching { mp?.release() }
    }
}
