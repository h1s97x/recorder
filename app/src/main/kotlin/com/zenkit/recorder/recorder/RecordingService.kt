package com.zenkit.recorder.recorder

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.zenkit.recorder.RecorderApplication
import com.zenkit.recorder.data.AndroidMediaRecorderEngine
import com.zenkit.recorder.data.AudioRecorderEngine
import com.zenkit.recorder.data.MarkerSidecar
import com.zenkit.recorder.data.WavAudioRecorderEngine
import com.zenkit.recorder.data.WaveformSidecar
import com.zenkit.recorder.domain.recording.RecorderStatus
import com.zenkit.recorder.domain.recording.RecordingClock
import com.zenkit.recorder.domain.recording.RecordingClockState
import com.zenkit.recorder.domain.recording.RecordingDraft
import com.zenkit.recorder.domain.recording.RecordingFormat
import com.zenkit.recorder.domain.recording.RecordingMarkers
import com.zenkit.recorder.domain.recording.RecordingSettings
import com.zenkit.recorder.domain.recording.Waveform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

/**
 * Foreground service that owns the MediaRecorder session so recording keeps running while the
 * screen is off or the app is in the background. It publishes state through [RecorderController].
 */
class RecordingService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var engine: AudioRecorderEngine? = null
    private var clockState = RecordingClockState()
    private var waveform: List<Float> = emptyList()
    private val recordedWaveform = mutableListOf<Float>()
    private var draft: RecordingDraft? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var focusRequest: AudioFocusRequest? = null
    private var hasAudioFocus = false
    private var tickerJob: Job? = null
    private var lastNotifiedSecond = -1L
    private var lastNotifiedStatus: RecorderStatus? = null
    private var pausedByFocusLoss = false
    private var finishing = false
    private var durationLimitMs = 0L
    private val markers = mutableListOf<Long>()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startRecording()
            ACTION_PAUSE -> pauseRecording()
            ACTION_RESUME -> resumeRecording()
            ACTION_TOGGLE -> togglePause()
            ACTION_MARK -> markMoment()
            ACTION_STOP -> stopAndSave()
            else -> if (!RecordingClock.isActive(clockState)) stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun startRecording() {
        if (RecordingClock.isActive(clockState) || finishing) return
        try {
            val initial = RecordingNotifier.build(this, RecorderStatus.RECORDING, 0L)
            ServiceCompat.startForeground(
                this,
                RecordingNotifier.NOTIFICATION_ID,
                initial,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
            )
        } catch (_: Throwable) {
            RecorderController.update {
                it.copy(status = RecorderStatus.IDLE, elapsedMs = 0L, waveform = emptyList(), error = RecorderError.START_FAILED)
            }
            stopSelf()
            return
        }

        val container = (application as RecorderApplication).container
        val settings = runCatching { container.recordingSettingsStore.load() }.getOrDefault(RecordingSettings())
        val repository = container.repository
        val newDraft = runCatching {
            repository.createDraft(System.currentTimeMillis(), settings.format.extension)
        }.getOrNull()
        if (newDraft == null) {
            RecorderController.update {
                it.copy(status = RecorderStatus.IDLE, elapsedMs = 0L, waveform = emptyList(), error = RecorderError.START_FAILED)
            }
            stopForegroundCompat()
            stopSelf()
            return
        }
        val newEngine: AudioRecorderEngine = when (settings.format) {
            RecordingFormat.M4A -> AndroidMediaRecorderEngine(
                applicationContext,
                settings.quality.bitRate,
                settings.sampleRate.hz,
            )
            RecordingFormat.WAV -> WavAudioRecorderEngine(settings.sampleRate.hz)
        }
        try {
            newEngine.start(newDraft.tempFilePath)
        } catch (_: Throwable) {
            newEngine.release()
            runCatching { File(newDraft.tempFilePath).delete() }
            RecorderController.update {
                it.copy(status = RecorderStatus.IDLE, elapsedMs = 0L, waveform = emptyList(), error = RecorderError.START_FAILED)
            }
            stopForegroundCompat()
            stopSelf()
            return
        }

        engine = newEngine
        draft = newDraft
        durationLimitMs = settings.durationLimit.durationMs
        clockState = RecordingClock.start(SystemClock.elapsedRealtime())
        waveform = emptyList()
        recordedWaveform.clear()
        markers.clear()
        lastNotifiedSecond = -1L
        lastNotifiedStatus = null
        pausedByFocusLoss = false
        acquireWakeLock()
        requestAudioFocus()
        RecorderController.reset()
        RecorderController.update { it.copy(status = RecorderStatus.RECORDING) }
        startTicker()
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive && RecordingClock.isActive(clockState)) {
                val now = SystemClock.elapsedRealtime()
                val status = clockState.status
                val elapsed = RecordingClock.elapsed(clockState, now)
                if (status == RecorderStatus.RECORDING) {
                    val amplitude = engine?.maxAmplitude() ?: 0
                    val level = Waveform.normalize(amplitude)
                    waveform = Waveform.append(waveform, level)
                    recordedWaveform += level
                }
                RecorderController.update {
                    it.copy(status = status, elapsedMs = elapsed, waveform = waveform)
                }
                val second = elapsed / 1000L
                if (second != lastNotifiedSecond || status != lastNotifiedStatus) {
                    lastNotifiedSecond = second
                    lastNotifiedStatus = status
                    RecordingNotifier.update(this@RecordingService, status, elapsed, pausedByFocusLoss)
                }
                val limit = durationLimitMs
                if (status != RecorderStatus.IDLE && limit > 0L && elapsed >= limit) {
                    // Duration limit reached: stop and save like the user tapped stop.
                    stopAndSave()
                    return@launch
                }
                delay(SAMPLE_INTERVAL_MS)
            }
        }
    }

    private fun pauseRecording(byFocusLoss: Boolean = false) {
        if (clockState.status != RecorderStatus.RECORDING) {
            if (!RecordingClock.isActive(clockState)) stopSelf()
            return
        }
        runCatching { engine?.pause() }
        abandonAudioFocus()
        pausedByFocusLoss = byFocusLoss
        clockState = RecordingClock.pause(clockState, SystemClock.elapsedRealtime())
        val elapsed = RecordingClock.elapsed(clockState, SystemClock.elapsedRealtime())
        RecorderController.update {
            it.copy(status = RecorderStatus.PAUSED, elapsedMs = elapsed, pausedByFocusLoss = pausedByFocusLoss)
        }
        pushNotification(RecorderStatus.PAUSED, elapsed, force = true)
    }

    private fun resumeRecording() {
        if (clockState.status != RecorderStatus.PAUSED) {
            if (!RecordingClock.isActive(clockState)) stopSelf()
            return
        }
        runCatching { engine?.resume() }
        pausedByFocusLoss = false
        requestAudioFocus()
        clockState = RecordingClock.resume(clockState, SystemClock.elapsedRealtime())
        val elapsed = RecordingClock.elapsed(clockState, SystemClock.elapsedRealtime())
        RecorderController.update {
            it.copy(status = RecorderStatus.RECORDING, elapsedMs = elapsed, pausedByFocusLoss = false)
        }
        pushNotification(RecorderStatus.RECORDING, elapsed, force = true)
    }

    private fun togglePause() {
        when (clockState.status) {
            RecorderStatus.RECORDING -> pauseRecording()
            RecorderStatus.PAUSED -> resumeRecording()
            RecorderStatus.IDLE -> stopSelf()
        }
    }

    /** Adds a marker at the current position; works while recording or paused, ignored when idle. */
    private fun markMoment() {
        if (clockState.status == RecorderStatus.IDLE) return
        val elapsed = RecordingClock.elapsed(clockState, SystemClock.elapsedRealtime())
        val updated = RecordingMarkers.add(markers, elapsed)
        if (updated == markers) return
        markers.clear()
        markers.addAll(updated)
        val snapshot = markers.toList()
        RecorderController.update { it.copy(markers = snapshot) }
    }

    private fun stopAndSave() {
        if (finishing) return
        if (!RecordingClock.isActive(clockState) && engine == null && draft == null) {
            // Nothing to finalize (e.g. a stale STOP action); keep one-shot UI events untouched.
            stopForegroundCompat()
            stopSelf()
            return
        }
        finishing = true
        tickerJob?.cancel()
        tickerJob = null

        val now = SystemClock.elapsedRealtime()
        val elapsed = RecordingClock.elapsed(clockState, now)
        val wasActive = RecordingClock.isActive(clockState)
        val currentDraft = draft
        val currentEngine = engine
        clockState = RecordingClock.stop(clockState, now)

        var stopFailed = false
        if (wasActive && currentEngine != null) {
            try {
                currentEngine.stop()
            } catch (_: Throwable) {
                stopFailed = true
            }
            currentEngine.release()
        } else {
            currentEngine?.release()
        }
        engine = null
        draft = null

        var savedTitle: String? = null
        var error: RecorderError? = null
        if (currentDraft != null) {
            val temp = File(currentDraft.tempFilePath)
            val target = File(currentDraft.filePath)
            val valid = !stopFailed && temp.isFile && temp.length() > 0L
            if (valid) {
                if (target.exists()) {
                    target.delete()
                    target.parentFile?.let {
                        WaveformSidecar.delete(it, target.name)
                        MarkerSidecar.delete(it, target.name)
                    }
                }
                if (temp.renameTo(target)) {
                    savedTitle = currentDraft.title
                    saveWaveform(target)
                    saveMarkers(target, markers.toList())
                } else {
                    temp.delete()
                    error = RecorderError.STOP_FAILED
                }
            } else {
                temp.delete()
                error = if (elapsed >= MIN_VALID_DURATION_MS) RecorderError.STOP_FAILED else RecorderError.TOO_SHORT
            }
        }

        abandonAudioFocus()
        releaseWakeLock()
        pausedByFocusLoss = false
        waveform = emptyList()
        recordedWaveform.clear()
        markers.clear()
        RecorderController.update {
            it.copy(
                status = RecorderStatus.IDLE,
                elapsedMs = 0L,
                waveform = emptyList(),
                savedTitle = savedTitle,
                error = error,
                pausedByFocusLoss = false,
                markers = emptyList(),
            )
        }
        stopForegroundCompat()
        stopSelf()
        // A new startService() may reuse this instance before onDestroy(); allow it to start again
        // instead of silently skipping startForeground(), which would crash a foreground service start.
        finishing = false
    }

    override fun onDestroy() {
        tickerJob?.cancel()
        tickerJob = null
        val currentEngine = engine
        engine = null
        if (currentEngine != null && !finishing) {
            runCatching { currentEngine.stop() }
            currentEngine.release()
            // System-initiated teardown mid-recording: keep the .part draft (plus its waveform sidecar)
            // on disk so the next launch can offer to restore or discard it instead of publishing a
            // possibly unfinalized file straight into the library.
            draft?.let { d ->
                val temp = File(d.tempFilePath)
                if (temp.isFile && temp.length() > 0L) {
                    saveWaveform(temp)
                    saveMarkers(temp, markers.toList())
                } else {
                    temp.delete()
                }
            }
        }
        draft = null
        recordedWaveform.clear()
        markers.clear()
        abandonAudioFocus()
        releaseWakeLock()
        if (RecordingClock.isActive(clockState)) {
            clockState = RecordingClock.stop(clockState, SystemClock.elapsedRealtime())
            RecorderController.update {
                it.copy(status = RecorderStatus.IDLE, elapsedMs = 0L, waveform = emptyList(), markers = emptyList())
            }
        }
        scope.cancel()
        super.onDestroy()
    }

    /** Persists the downsampled recording-time waveform next to the saved audio file. */
    private fun saveWaveform(target: File) {
        val dir = target.parentFile ?: return
        val levels = Waveform.downsample(recordedWaveform, Waveform.DEFAULT_CAPACITY)
        WaveformSidecar.write(dir, target.name, levels)
    }

    /** Persists markers next to the audio file (for a `.part` draft, keyed by its temp name). */
    private fun saveMarkers(target: File, saved: List<Long>) {
        if (saved.isEmpty()) return
        val dir = target.parentFile ?: return
        MarkerSidecar.write(dir, target.name, saved)
    }

    private fun pushNotification(status: RecorderStatus, elapsedMs: Long, force: Boolean = false) {
        val second = elapsedMs / 1000L
        if (!force && second == lastNotifiedSecond && status == lastNotifiedStatus) return
        lastNotifiedSecond = second
        lastNotifiedStatus = status
        RecordingNotifier.update(this, status, elapsedMs, pausedByFocusLoss)
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        val lock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "zenkit:recording")
        lock.setReferenceCounted(false)
        runCatching {
            lock.acquire(MAX_WAKE_LOCK_MS)
            wakeLock = lock
        }
    }

    private fun releaseWakeLock() {
        val lock = wakeLock
        wakeLock = null
        runCatching { if (lock?.isHeld == true) lock.release() }
    }

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            // Another app (e.g. an incoming call or music playback) took over: pause and yield.
            // Focus is abandoned, so the user resumes manually once the interruption ends.
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            -> if (!finishing && clockState.status == RecorderStatus.RECORDING) pauseRecording(byFocusLoss = true)
        }
    }

    private fun requestAudioFocus() {
        if (hasAudioFocus) return
        val manager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val request = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setOnAudioFocusChangeListener(focusListener, Handler(Looper.getMainLooper()))
            .build()
            .also { focusRequest = it }
        val granted = runCatching { manager.requestAudioFocus(request) }.getOrDefault(AudioManager.AUDIOFOCUS_REQUEST_FAILED)
        hasAudioFocus = granted == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    private fun abandonAudioFocus() {
        if (!hasAudioFocus) return
        hasAudioFocus = false
        val manager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val request = focusRequest ?: return
        runCatching { manager.abandonAudioFocusRequest(request) }
    }

    private fun stopForegroundCompat() {
        runCatching { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE) }
    }

    companion object {
        const val ACTION_START = "com.zenkit.recorder.action.START"
        const val ACTION_PAUSE = "com.zenkit.recorder.action.PAUSE"
        const val ACTION_RESUME = "com.zenkit.recorder.action.RESUME"
        const val ACTION_TOGGLE = "com.zenkit.recorder.action.TOGGLE"
        const val ACTION_MARK = "com.zenkit.recorder.action.MARK"
        const val ACTION_STOP = "com.zenkit.recorder.action.STOP"

        private const val SAMPLE_INTERVAL_MS = 80L
        private const val MIN_VALID_DURATION_MS = 1_000L
        private const val MAX_WAKE_LOCK_MS = 6 * 60 * 60 * 1000L

        fun start(context: Context) {
            try {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, RecordingService::class.java).setAction(ACTION_START),
                )
            } catch (_: Throwable) {
                RecorderController.update {
                    it.copy(status = RecorderStatus.IDLE, error = RecorderError.START_FAILED)
                }
            }
        }

        fun pause(context: Context) = send(context, ACTION_PAUSE)

        fun resume(context: Context) = send(context, ACTION_RESUME)

        fun toggle(context: Context) = send(context, ACTION_TOGGLE)

        fun mark(context: Context) = send(context, ACTION_MARK)

        fun stop(context: Context) = send(context, ACTION_STOP)

        private fun send(context: Context, action: String) {
            runCatching { context.startService(Intent(context, RecordingService::class.java).setAction(action)) }
        }
    }
}
