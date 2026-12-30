package com.zenkit.recorder.recorder

import com.zenkit.recorder.domain.recording.RecorderStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class RecorderError { START_FAILED, STOP_FAILED, TOO_SHORT }

/** Snapshot of the active recording session plus one-shot result/error events. */
data class RecorderUiState(
    val status: RecorderStatus = RecorderStatus.IDLE,
    val elapsedMs: Long = 0L,
    val waveform: List<Float> = emptyList(),
    val savedTitle: String? = null,
    val error: RecorderError? = null,
    /** True while paused because another app took audio focus; shows a prompt until the user resumes. */
    val pausedByFocusLoss: Boolean = false,
    /** Marker (bookmark) positions in milliseconds for the current session, sorted. */
    val markers: List<Long> = emptyList(),
)

/**
 * In-process bridge between [RecordingService] (the source of truth while recording) and
 * Compose ViewModels. The service and the UI always run in the same process.
 */
object RecorderController {
    private val _state = MutableStateFlow(RecorderUiState())
    val state: StateFlow<RecorderUiState> = _state.asStateFlow()

    internal fun update(transform: (RecorderUiState) -> RecorderUiState) {
        _state.update(transform)
    }

    internal fun reset() {
        _state.value = RecorderUiState()
    }

    /** Clears the one-shot "saved" event after the UI has shown feedback. */
    fun consumeSaved() {
        _state.update { if (it.savedTitle != null) it.copy(savedTitle = null) else it }
    }

    /** Clears the one-shot error event after the UI has shown feedback. */
    fun consumeError() {
        _state.update { if (it.error != null) it.copy(error = null) else it }
    }
}
