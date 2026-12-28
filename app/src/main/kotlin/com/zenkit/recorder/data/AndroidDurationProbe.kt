package com.zenkit.recorder.data

import android.media.MediaMetadataRetriever
import java.io.File

/** Reads the duration of an m4a file via platform metadata; returns 0 when unreadable. */
object AndroidDurationProbe {
    fun probe(file: File): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }
}
