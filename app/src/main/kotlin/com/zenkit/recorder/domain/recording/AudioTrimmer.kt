package com.zenkit.recorder.domain.recording

/** Cuts `[startMs, endMs]` of [source] into [target]; true only when a playable file was written. */
fun interface AudioTrimmer {
    fun trim(source: java.io.File, startMs: Long, endMs: Long, target: java.io.File): Boolean
}

/** Reads marker timestamps (milliseconds) for a library audio file. */
interface MarkerSource {
    suspend fun load(fileName: String): List<Long>
}
