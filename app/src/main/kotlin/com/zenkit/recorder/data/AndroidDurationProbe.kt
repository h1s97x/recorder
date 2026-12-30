package com.zenkit.recorder.data

import android.media.MediaMetadataRetriever
import com.zenkit.recorder.domain.recording.WavFormat
import java.io.File

/** Reads the duration of a recording (.wav from its header, others via platform metadata); 0 when unreadable. */
object AndroidDurationProbe {
    fun probe(file: File): Long {
        if (file.name.endsWith(".wav", ignoreCase = true)) {
            val wavDuration = WavFormat.durationMs(file)
            if (wavDuration > 0L) return wavDuration
        }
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
