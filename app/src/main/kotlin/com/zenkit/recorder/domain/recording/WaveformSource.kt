package com.zenkit.recorder.domain.recording

/** Loads the persisted waveform for a recording inside the library; null when none was saved. */
fun interface WaveformSource {
    suspend fun load(fileName: String): List<Float>?
}
