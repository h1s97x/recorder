package com.zenkit.recorder.recorder

import android.content.Context
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.StateFlow

/** Bridges the record screen to [RecordingService]; the service owns all recording state. */
class RecorderViewModel : ViewModel() {
    val state: StateFlow<RecorderUiState> = RecorderController.state

    fun start(context: Context) {
        RecorderController.consumeError()
        RecordingService.start(context.applicationContext)
    }

    fun pause(context: Context) = RecordingService.pause(context.applicationContext)

    fun resume(context: Context) = RecordingService.resume(context.applicationContext)

    fun stop(context: Context) = RecordingService.stop(context.applicationContext)

    /** Adds a marker at the current recording position (ignored while idle). */
    fun mark(context: Context) = RecordingService.mark(context.applicationContext)

    fun consumeSaved() = RecorderController.consumeSaved()

    fun consumeError() = RecorderController.consumeError()
}
