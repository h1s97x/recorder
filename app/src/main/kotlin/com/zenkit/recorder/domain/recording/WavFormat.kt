package com.zenkit.recorder.domain.recording

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Metadata of a PCM WAV file parsed from its RIFF chunks. */
data class WavInfo(
    val sampleRate: Int,
    val channels: Int,
    val bitsPerSample: Int,
    val dataOffset: Long,
    val dataSize: Long,
) {
    /** Bytes per sample frame across all channels. */
    val blockAlign: Int get() = channels * (bitsPerSample / 8)

    /** Bytes per second of audio. */
    val byteRate: Int get() = sampleRate * blockAlign

    /** Playing time of the data chunk, rounded down to whole milliseconds. */
    fun durationMs(): Long = if (byteRate <= 0) 0L else dataSize * 1000L / byteRate
}

/**
 * Pure-Kotlin helpers for canonical PCM WAV files (no platform audio APIs): builds headers for
 * the [WavAudioRecorderEngine] and parses existing files so duration probing and trimming can
 * work for both in-app recordings and imported PCM WAV files.
 */
object WavFormat {
    const val HEADER_SIZE = 44
    const val CHANNELS = 1
    const val BITS_PER_SAMPLE = 16
    const val PCM_FORMAT = 1

    private const val MAX_RIFF_PAYLOAD = 0xFFFF_FFFFL - 36L
    private const val MAX_CHUNKS = 64
    private val RIFF = "RIFF".toByteArray(Charsets.US_ASCII)
    private val WAVE = "WAVE".toByteArray(Charsets.US_ASCII)
    private val FMT = "fmt ".toByteArray(Charsets.US_ASCII)
    private val DATA = "data".toByteArray(Charsets.US_ASCII)

    /** Builds a canonical 44-byte RIFF/WAVE header followed by [dataBytes] bytes of PCM data. */
    fun header(
        dataBytes: Long,
        sampleRate: Int,
        channels: Int = CHANNELS,
        bitsPerSample: Int = BITS_PER_SAMPLE,
    ): ByteArray {
        val data = dataBytes.coerceIn(0L, MAX_RIFF_PAYLOAD)
        val blockAlign = channels * (bitsPerSample / 8)
        val byteRate = sampleRate * blockAlign
        val buffer = ByteBuffer.allocate(HEADER_SIZE).order(ByteOrder.LITTLE_ENDIAN)
        buffer.put(RIFF)
        buffer.putInt((36L + data).toInt())
        buffer.put(WAVE)
        buffer.put(FMT)
        buffer.putInt(16)
        buffer.putShort(PCM_FORMAT.toShort())
        buffer.putShort(channels.toShort())
        buffer.putInt(sampleRate)
        buffer.putInt(byteRate)
        buffer.putShort(blockAlign.toShort())
        buffer.putShort(bitsPerSample.toShort())
        buffer.put(DATA)
        buffer.putInt(data.toInt())
        return buffer.array()
    }

    /**
     * Parses the RIFF chunks of [file] and returns its PCM metadata, or null when the file is
     * not a PCM WAV (compressed/float codecs, truncated headers, missing data chunk, I/O errors).
     * A zero or oversized data chunk size (streaming writers) is read as "until end of file".
     */
    fun parse(file: File): WavInfo? = try {
        if (!file.isFile) {
            null
        } else {
            RandomAccessFile(file, "r").use { raf -> parse(raf) }
        }
    } catch (_: Throwable) {
        null
    }

    /** Playing time of a PCM WAV file in milliseconds; 0 when unreadable. */
    fun durationMs(file: File): Long = parse(file)?.durationMs() ?: 0L

    private fun parse(raf: RandomAccessFile): WavInfo? {
        val length = raf.length()
        if (length < 12L) return null
        val riff = ByteArray(12)
        raf.readFully(riff)
        if (!riff.copyOfRange(0, 4).contentEquals(RIFF) || !riff.copyOfRange(8, 12).contentEquals(WAVE)) {
            return null
        }
        var format = 0
        var channels = 0
        var sampleRate = 0
        var bitsPerSample = 0
        var sawFmt = false
        var dataOffset = -1L
        var declaredDataSize = 0L
        val chunkHeader = ByteArray(8)
        val fmtBody = ByteArray(16)
        var pos = 12L
        var scanned = 0
        while (pos + 8L <= length && scanned++ < MAX_CHUNKS) {
            raf.seek(pos)
            raf.readFully(chunkHeader)
            val chunkSize = littleEndianInt(chunkHeader, 4).toLong() and 0xFFFF_FFFFL
            val bodyPos = pos + 8L
            when {
                chunkHeader.copyOfRange(0, 4).contentEquals(FMT) -> {
                    if (chunkSize < 16L || bodyPos + 16L > length) return null
                    raf.seek(bodyPos)
                    raf.readFully(fmtBody)
                    format = littleEndianShort(fmtBody, 0)
                    channels = littleEndianShort(fmtBody, 2)
                    sampleRate = littleEndianInt(fmtBody, 4)
                    bitsPerSample = littleEndianShort(fmtBody, 14)
                    sawFmt = true
                }
                chunkHeader.copyOfRange(0, 4).contentEquals(DATA) -> {
                    dataOffset = bodyPos
                    declaredDataSize = chunkSize
                    break
                }
            }
            // RIFF chunks are word-aligned: odd-sized bodies carry one padding byte.
            pos = bodyPos + chunkSize + (chunkSize and 1L)
        }
        if (!sawFmt || dataOffset < 0L) return null
        if (format != PCM_FORMAT || channels <= 0 || sampleRate <= 0) return null
        if (bitsPerSample <= 0 || bitsPerSample % 8 != 0) return null
        val available = (length - dataOffset).coerceAtLeast(0L)
        val dataSize = if (declaredDataSize == 0L || declaredDataSize > available) available else declaredDataSize
        return WavInfo(
            sampleRate = sampleRate,
            channels = channels,
            bitsPerSample = bitsPerSample,
            dataOffset = dataOffset,
            dataSize = dataSize,
        )
    }

    private fun littleEndianInt(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)

    private fun littleEndianShort(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)
}
