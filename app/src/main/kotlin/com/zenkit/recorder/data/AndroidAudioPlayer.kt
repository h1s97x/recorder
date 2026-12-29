package com.zenkit.recorder.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat

/**
 * MediaPlayer implementation with audio focus and headset-unplug handling.
 * All calls are expected on the main thread.
 */
class AndroidAudioPlayer(context: Context) : AudioPlayer {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val focusListener = AudioManager.OnAudioFocusChangeListener { change -> onFocusChanged(change) }
    private val focusRequest: AudioFocusRequest? = audioManager?.let { manager ->
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setAcceptsDelayedFocusGain(false)
            .setWillPauseWhenDucked(false)
            .setOnAudioFocusChangeListener(focusListener, mainHandler)
            .build()
    }
    private var hasFocus = false
    private var resumeOnGain = false
    private var noisyRegistered = false
    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != AudioManager.ACTION_AUDIO_BECOMING_NOISY) return
            val mp = player ?: return
            if (!isPlaying(mp)) return
            pauseInternal(mp)
            abandonFocus()
            onFocusPaused?.invoke()
        }
    }

    private var player: MediaPlayer? = null

    override var onCompletion: (() -> Unit)? = null
    override var onFocusPaused: (() -> Unit)? = null
    override var onFocusResumed: (() -> Unit)? = null

    override fun load(path: String) {
        releaseInternal()
        val mp = MediaPlayer()
        try {
            mp.setDataSource(path)
            mp.prepare()
            mp.setOnCompletionListener {
                resumeOnGain = false
                abandonFocus()
                onCompletion?.invoke()
            }
        } catch (t: Throwable) {
            runCatching { mp.release() }
            throw t
        }
        player = mp
        registerNoisyReceiver()
    }

    override fun play(): Boolean {
        val mp = player ?: return false
        if (!requestFocus()) return false
        resumeOnGain = false
        // Restore full volume in case a previous session was ducked before losing focus.
        runCatching { mp.setVolume(1f, 1f) }
        if (runCatching { mp.start() }.isSuccess) return true
        abandonFocus()
        return false
    }

    override fun pause() {
        val mp = player ?: return
        resumeOnGain = false
        pauseInternal(mp)
        abandonFocus()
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
        resumeOnGain = false
        abandonFocus()
        releaseInternal()
    }

    private fun onFocusChanged(change: Int) {
        val mp = player
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                resumeOnGain = false
                abandonFocus()
                runCatching { mp?.setVolume(1f, 1f) }
                if (mp != null && isPlaying(mp)) {
                    pauseInternal(mp)
                    onFocusPaused?.invoke()
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                if (mp != null && isPlaying(mp)) {
                    pauseInternal(mp)
                    resumeOnGain = true
                    onFocusPaused?.invoke()
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                runCatching { mp?.setVolume(DUCK_VOLUME, DUCK_VOLUME) }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                runCatching { mp?.setVolume(1f, 1f) }
                if (resumeOnGain && mp != null) {
                    resumeOnGain = false
                    if (runCatching { mp.start() }.isSuccess) onFocusResumed?.invoke()
                }
            }
        }
    }

    private fun requestFocus(): Boolean {
        if (hasFocus) return true
        val manager = audioManager ?: return true
        val request = focusRequest ?: return true
        val result = runCatching { manager.requestAudioFocus(request) }.getOrDefault(AudioManager.AUDIOFOCUS_REQUEST_FAILED)
        hasFocus = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        return hasFocus
    }

    private fun abandonFocus() {
        val manager = audioManager ?: return
        val request = focusRequest ?: return
        if (!hasFocus) return
        hasFocus = false
        runCatching { manager.abandonAudioFocusRequest(request) }
    }

    private fun pauseInternal(mp: MediaPlayer) {
        runCatching { if (mp.isPlaying) mp.pause() }
    }

    private fun isPlaying(mp: MediaPlayer): Boolean = runCatching { mp.isPlaying }.getOrDefault(false)

    private fun registerNoisyReceiver() {
        if (noisyRegistered) return
        runCatching {
            ContextCompat.registerReceiver(
                appContext,
                noisyReceiver,
                IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            noisyRegistered = true
        }
    }

    private fun unregisterNoisyReceiver() {
        if (!noisyRegistered) return
        noisyRegistered = false
        runCatching { appContext.unregisterReceiver(noisyReceiver) }
    }

    private fun releaseInternal() {
        unregisterNoisyReceiver()
        val mp = player
        player = null
        runCatching { mp?.setOnCompletionListener(null) }
        runCatching { mp?.reset() }
        runCatching { mp?.release() }
    }

    private companion object {
        const val DUCK_VOLUME = 0.25f
    }
}
