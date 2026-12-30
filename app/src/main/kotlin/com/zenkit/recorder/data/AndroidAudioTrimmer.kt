package com.zenkit.recorder.data

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import com.zenkit.recorder.domain.recording.AudioTrimmer
import com.zenkit.recorder.domain.recording.WavFormat
import java.io.File
import java.nio.ByteBuffer

/**
 * Trims a recording without re-encoding. M4A/AAC files have the first audio track's samples
 * inside `[startMs, endMs]` copied into a fresh MPEG-4 container with timestamps re-based to
 * zero; PCM WAV files are sliced at sample-frame boundaries with a rewritten canonical header.
 */
class AndroidAudioTrimmer : AudioTrimmer {
    override fun trim(source: File, startMs: Long, endMs: Long, target: File): Boolean =
        if (source.name.endsWith(".wav", ignoreCase = true)) {
            WavFormat.slice(source, startMs, endMs, target)
        } else {
            trimM4a(source, startMs, endMs, target)
        }

    private fun trimM4a(source: File, startMs: Long, endMs: Long, target: File): Boolean {
        val startUs = startMs.coerceAtLeast(0L) * 1000L
        val endUs = endMs.coerceAtLeast(0L) * 1000L
        if (endUs <= startUs) return false
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        return try {
            extractor.setDataSource(source.absolutePath)
            val trackIndex = (0 until extractor.trackCount).firstOrNull { index ->
                extractor.getTrackFormat(index).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: return false
            extractor.selectTrack(trackIndex)
            val format = extractor.getTrackFormat(trackIndex)
            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            muxer = MediaMuxer(target.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val outTrack = muxer.addTrack(format)
            muxer.start()
            muxerStarted = true
            val declared = if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE)
            } else {
                0
            }
            val buffer = ByteBuffer.allocate(maxOf(declared, DEFAULT_SAMPLE_BUFFER_BYTES))
            val info = MediaCodec.BufferInfo()
            var firstPtsUs = -1L
            var written = 0
            while (true) {
                val sampleTimeUs = extractor.sampleTime
                if (sampleTimeUs < 0L || sampleTimeUs > endUs) break
                val size = extractor.readSampleData(buffer, 0)
                if (size < 0) break
                if (sampleTimeUs >= startUs) {
                    if (firstPtsUs < 0L) firstPtsUs = sampleTimeUs
                    info.offset = 0
                    info.size = size
                    info.presentationTimeUs = sampleTimeUs - firstPtsUs
                    info.flags = extractor.sampleFlags
                    muxer.writeSampleData(outTrack, buffer, info)
                    written++
                }
                if (!extractor.advance()) break
            }
            if (muxerStarted) {
                muxer.stop()
                muxerStarted = false
            }
            written > 0
        } catch (_: Throwable) {
            false
        } finally {
            if (muxerStarted) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
        }
    }

    private companion object {
        const val DEFAULT_SAMPLE_BUFFER_BYTES = 256 * 1024
    }
}
