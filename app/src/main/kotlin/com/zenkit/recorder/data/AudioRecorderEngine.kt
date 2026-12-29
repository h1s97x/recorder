package com.zenkit.recorder.data

/** Thin abstraction over MediaRecorder so the foreground service can be driven in isolation. */
interface AudioRecorderEngine {
    fun start(outputPath: String)
    fun pause()
    fun resume()

    /** Stops the recorder and finalises the output file. May throw when no valid data was recorded. */
    fun stop()
    fun release()
    fun maxAmplitude(): Int
}
