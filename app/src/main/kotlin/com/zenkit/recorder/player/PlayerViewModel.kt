package com.zenkit.recorder.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zenkit.recorder.data.AudioPlayer
import com.zenkit.recorder.domain.recording.MarkerSource
import com.zenkit.recorder.domain.recording.PlaybackMath
import com.zenkit.recorder.domain.recording.PlaybackSpeed
import com.zenkit.recorder.domain.recording.Recording
import com.zenkit.recorder.domain.recording.RecordingRepository
import com.zenkit.recorder.domain.recording.RenameResult
import com.zenkit.recorder.domain.recording.TrimResult
import com.zenkit.recorder.domain.recording.Waveform
import com.zenkit.recorder.domain.recording.WaveformSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Which self-drawn dialog the player screen is currently showing. */
enum class PlayerDialog { RENAME, DELETE, TRIM }

data class PlayerUiState(
    val recording: Recording? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val speed: PlaybackSpeed = PlaybackSpeed.X1,
    val completed: Boolean = false,
    val loadFailed: Boolean = false,
    val dialog: PlayerDialog? = null,
    val waveform: List<Float> = emptyList(),
    val markers: List<Long> = emptyList(),
)

/** Playback screen state holder: play/pause, seek, speed, rename and delete for one recording. */
class PlayerViewModel(
    private val repository: RecordingRepository,
    private val player: AudioPlayer,
    private val autoPlay: Boolean = true,
    private val speedStore: PlaybackSpeedStore? = null,
    private val waveformSource: WaveformSource? = null,
    private val markerSource: MarkerSource? = null,
) : ViewModel() {

    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private var tickerJob: Job? = null
    private var waveformJob: Job? = null
    private var markerJob: Job? = null

    init {
        player.onCompletion = { onPlaybackCompleted() }
        player.onFocusPaused = { onFocusPaused() }
        player.onFocusResumed = { onFocusResumed() }
    }

    fun open(recording: Recording) {
        tickerJob?.cancel()
        tickerJob = null
        waveformJob?.cancel()
        waveformJob = null
        markerJob?.cancel()
        markerJob = null
        player.release()
        _state.value = PlayerUiState(
            recording = recording,
            durationMs = recording.durationMs,
            waveform = Waveform.placeholder(recording.fileName),
        )
        try {
            player.load(recording.filePath)
        } catch (_: Throwable) {
            _state.update { it.copy(loadFailed = true) }
            return
        }
        val playerDuration = player.durationMs()
        val duration = if (playerDuration > 0L) playerDuration else recording.durationMs.coerceAtLeast(0L)
        val speed = runCatching { speedStore?.load() }.getOrNull() ?: PlaybackSpeed.X1
        player.setSpeed(speed.rate)
        _state.update { it.copy(durationMs = duration, speed = speed) }
        loadWaveform(recording.fileName)
        loadMarkers(recording.fileName)
        if (autoPlay) startPlayback()
        startTicker()
    }

    fun togglePlay() {
        val current = _state.value
        if (current.recording == null || current.loadFailed) return
        if (current.isPlaying) {
            player.pause()
            _state.update { it.copy(isPlaying = false) }
            return
        }
        if (current.completed || (current.durationMs > 0L && current.positionMs >= current.durationMs)) {
            player.seekTo(0L)
            _state.update { it.copy(positionMs = 0L, completed = false) }
        }
        startPlayback()
    }

    fun pause() {
        if (!_state.value.isPlaying) return
        player.pause()
        _state.update { it.copy(isPlaying = false) }
    }

    fun seekTo(positionMs: Long) {
        val current = _state.value
        if (current.recording == null || current.loadFailed) return
        val target = PlaybackMath.clampPosition(positionMs, current.durationMs)
        player.seekTo(target)
        _state.update { it.copy(positionMs = target, completed = false) }
    }

    /** Jumps playback to a saved bookmark; out-of-range values are clamped to the track. */
    fun seekToMarker(markerMs: Long) {
        seekTo(markerMs)
    }

    fun cycleSpeed() {
        val current = _state.value
        if (current.recording == null || current.loadFailed) return
        val next = current.speed.next()
        player.setSpeed(next.rate)
        runCatching { speedStore?.save(next) }
        _state.update { it.copy(speed = next) }
    }

    /**
     * Dialog visibility lives in the (retained) ViewModel state rather than saveable Compose state:
     * it survives rotation with the open player, but cannot resurface for a later recording once
     * the process was recreated and the player was closed.
     */
    fun showRenameDialog() {
        if (_state.value.recording == null) return
        _state.update { it.copy(dialog = PlayerDialog.RENAME) }
    }

    fun showDeleteDialog() {
        if (_state.value.recording == null) return
        _state.update { it.copy(dialog = PlayerDialog.DELETE) }
    }

    fun showTrimDialog() {
        val current = _state.value
        if (current.recording == null || current.loadFailed) return
        _state.update { it.copy(dialog = PlayerDialog.TRIM) }
    }

    fun dismissDialog() {
        _state.update { if (it.dialog != null) it.copy(dialog = null) else it }
    }

    suspend fun rename(newTitle: String): RenameResult {
        val current = _state.value.recording ?: return RenameResult.NotFound
        val result = try {
            repository.rename(current.fileName, newTitle)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Throwable) {
            return RenameResult.Failed
        }
        if (result is RenameResult.Success) {
            _state.update { it.copy(recording = result.recording) }
        }
        return result
    }

    /** Trims the open recording into a new file, leaving the original untouched. */
    suspend fun trim(startMs: Long, endMs: Long): TrimResult {
        val current = _state.value.recording ?: return TrimResult.Failed
        return try {
            repository.trim(current.fileName, startMs, endMs)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Throwable) {
            TrimResult.Failed
        }
    }

    suspend fun deleteCurrent(): Boolean {
        val current = _state.value.recording ?: return false
        val deleted = try {
            repository.delete(current.fileName)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Throwable) {
            false
        }
        if (deleted) close()
        return deleted
    }

    fun close() {
        tickerJob?.cancel()
        tickerJob = null
        waveformJob?.cancel()
        waveformJob = null
        markerJob?.cancel()
        markerJob = null
        player.release()
        _state.value = PlayerUiState()
    }

    private fun startPlayback() {
        if (!player.play()) {
            _state.update { it.copy(isPlaying = false) }
            return
        }
        _state.update { it.copy(isPlaying = true, completed = false) }
    }

    private fun onPlaybackCompleted() {
        _state.update { it.copy(isPlaying = false, positionMs = it.durationMs, completed = true) }
    }

    private fun onFocusPaused() {
        _state.update { if (it.isPlaying) it.copy(isPlaying = false) else it }
    }

    private fun onFocusResumed() {
        _state.update {
            if (it.recording != null && !it.loadFailed && !it.completed) {
                it.copy(isPlaying = true, completed = false)
            } else {
                it
            }
        }
    }

    /** Replaces the placeholder bars with the persisted recording-time waveform when one exists. */
    private fun loadWaveform(fileName: String) {
        waveformJob?.cancel()
        waveformJob = null
        val source = waveformSource ?: return
        waveformJob = viewModelScope.launch {
            val levels = try {
                source.load(fileName)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Throwable) {
                null
            }
            if (!levels.isNullOrEmpty() && _state.value.recording?.fileName == fileName) {
                _state.update { it.copy(waveform = levels) }
            }
        }
    }

    /** Loads bookmarks recorded alongside the audio; stays empty when none were saved. */
    private fun loadMarkers(fileName: String) {
        markerJob?.cancel()
        markerJob = null
        val source = markerSource ?: return
        markerJob = viewModelScope.launch {
            val saved = try {
                source.load(fileName)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Throwable) {
                emptyList()
            }
            if (saved.isNotEmpty() && _state.value.recording?.fileName == fileName) {
                _state.update { it.copy(markers = saved) }
            }
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (isActive) {
                delay(POLL_INTERVAL_MS)
                val current = _state.value
                if (current.recording != null && current.isPlaying) {
                    val position = PlaybackMath.clampPosition(player.currentPositionMs(), current.durationMs)
                    _state.update { it.copy(positionMs = position) }
                }
            }
        }
    }

    override fun onCleared() {
        close()
        super.onCleared()
    }

    companion object {
        const val POLL_INTERVAL_MS = 100L
    }
}
