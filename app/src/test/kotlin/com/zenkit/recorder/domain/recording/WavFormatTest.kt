package com.zenkit.recorder.domain.recording

import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WavFormatTest {

    private lateinit var dir: File

    @BeforeTest
    fun setUp() {
        dir = Files.createTempDirectory("wav-format-test").toFile()
    }

    @AfterTest
    fun tearDown() {
        dir.deleteRecursively()
    }

    private fun le32(value: Long): ByteArray =
        ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(value.toInt()).array()

    private fun fmtChunk(
        format: Int = WavFormat.PCM_FORMAT,
        channels: Int = 1,
        sampleRate: Int = 48_000,
        bits: Int = 16,
    ): ByteArray {
        val blockAlign = channels * bits / 8
        return ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN)
            .putShort(format.toShort())
            .putShort(channels.toShort())
            .putInt(sampleRate)
            .putInt(sampleRate * blockAlign)
            .putShort(blockAlign.toShort())
            .putShort(bits.toShort())
            .array()
    }

    private fun riff(vararg chunks: Pair<String, ByteArray>): ByteArray {
        val body = ByteArrayOutputStream()
        body.write("WAVE".toByteArray(Charsets.US_ASCII))
        for ((id, payload) in chunks) {
            body.write(id.toByteArray(Charsets.US_ASCII))
            body.write(le32(payload.size.toLong()))
            body.write(payload)
            if (payload.size % 2 == 1) body.write(0)
        }
        val content = body.toByteArray()
        val out = ByteArrayOutputStream()
        out.write("RIFF".toByteArray(Charsets.US_ASCII))
        out.write(le32(content.size.toLong()))
        out.write(content)
        return out.toByteArray()
    }

    @Test
    fun header_hasCanonicalRiffLayout() {
        val header = WavFormat.header(176_400L, 44_100)

        assertEquals(WavFormat.HEADER_SIZE, header.size)
        assertEquals("RIFF", String(header, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(header, 8, 4, Charsets.US_ASCII))
        assertEquals("fmt ", String(header, 12, 4, Charsets.US_ASCII))
        assertEquals("data", String(header, 36, 4, Charsets.US_ASCII))
        val bb = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(36 + 176_400, bb.getInt(4))
        assertEquals(16, bb.getInt(16))
        assertEquals(WavFormat.PCM_FORMAT, bb.getShort(20).toInt())
        assertEquals(1, bb.getShort(22).toInt())
        assertEquals(44_100, bb.getInt(24))
        assertEquals(88_200, bb.getInt(28))
        assertEquals(2, bb.getShort(32).toInt())
        assertEquals(16, bb.getShort(34).toInt())
        assertEquals(176_400, bb.getInt(40))
    }

    @Test
    fun header_supportsStereoAndClampsOversizedDataSize() {
        val stereo = ByteBuffer.wrap(WavFormat.header(1_000L, 48_000, channels = 2, bitsPerSample = 16))
            .order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(2, stereo.getShort(22).toInt())
        assertEquals(48_000, stereo.getInt(24))
        assertEquals(192_000, stereo.getInt(28))
        assertEquals(4, stereo.getShort(32).toInt())

        val clamped = ByteBuffer.wrap(WavFormat.header(0x1_0000_0000L, 44_100)).order(ByteOrder.LITTLE_ENDIAN)
        val maxPayload = 0xFFFF_FFFFL - 36L
        assertEquals(maxPayload, clamped.getInt(40).toLong() and 0xFFFF_FFFFL)
        assertEquals(0xFFFF_FFFFL, clamped.getInt(4).toLong() and 0xFFFF_FFFFL)
    }

    @Test
    fun parse_readsHeaderAndComputesDuration() {
        val data = ByteArray(176_400) { (it % 251).toByte() }
        val file = File(dir, "two-seconds.wav").apply {
            writeBytes(WavFormat.header(data.size.toLong(), 44_100) + data)
        }

        val info = WavFormat.parse(file)

        assertEquals(44_100, info?.sampleRate)
        assertEquals(1, info?.channels)
        assertEquals(16, info?.bitsPerSample)
        assertEquals(2, info?.blockAlign)
        assertEquals(88_200, info?.byteRate)
        assertEquals(44L, info?.dataOffset)
        assertEquals(176_400L, info?.dataSize)
        assertEquals(2_000L, info?.durationMs())
        assertEquals(2_000L, WavFormat.durationMs(file))
    }

    @Test
    fun parse_skipsExtraAndOddSizedChunksBeforeData() {
        val data = ByteArray(9_600) { 7 }
        val file = File(dir, "chunks.wav").apply {
            writeBytes(
                riff(
                    "LIST" to "INFOabcd".toByteArray(Charsets.US_ASCII),
                    "JUNK" to byteArrayOf(1, 2, 3),
                    "fmt " to fmtChunk(sampleRate = 48_000),
                    "data" to data,
                ),
            )
        }

        val info = WavFormat.parse(file)

        assertEquals(48_000, info?.sampleRate)
        assertEquals(1, info?.channels)
        assertEquals(16, info?.bitsPerSample)
        assertEquals(72L, info?.dataOffset)
        assertEquals(9_600L, info?.dataSize)
        assertEquals(100L, info?.durationMs())
    }

    @Test
    fun parse_treatsZeroOrOversizedDataSizeAsUntilEndOfFile() {
        val data = ByteArray(8_820) { 3 }
        val streaming = File(dir, "streaming.wav").apply {
            writeBytes(WavFormat.header(0L, 44_100) + data)
        }
        val streamingInfo = WavFormat.parse(streaming)
        assertEquals(8_820L, streamingInfo?.dataSize)
        assertEquals(100L, streamingInfo?.durationMs())

        val oversized = File(dir, "oversized.wav").apply {
            writeBytes(WavFormat.header(100_000L, 44_100) + data)
        }
        val oversizedInfo = WavFormat.parse(oversized)
        assertEquals(8_820L, oversizedInfo?.dataSize)
        assertEquals(100L, oversizedInfo?.durationMs())
    }

    @Test
    fun parse_ignoresTrailingBytesBeyondDeclaredDataChunk() {
        val data = ByteArray(8_820) { 1 }
        val file = File(dir, "trailing.wav").apply {
            writeBytes(WavFormat.header(data.size.toLong(), 44_100) + data + ByteArray(1_000) { 9 })
        }

        val info = WavFormat.parse(file)

        assertEquals(8_820L, info?.dataSize)
        assertEquals(100L, info?.durationMs())
    }

    @Test
    fun parse_rejectsNonWavNonPcmAndBrokenFiles() {
        assertNull(WavFormat.parse(File(dir, "missing.wav")))
        assertEquals(0L, WavFormat.durationMs(File(dir, "missing.wav")))

        val text = File(dir, "notes.wav").apply { writeText("not a wave file at all") }
        assertNull(WavFormat.parse(text))

        val tiny = File(dir, "tiny.wav").apply { writeBytes(ByteArray(8)) }
        assertNull(WavFormat.parse(tiny))

        val float = File(dir, "float.wav").apply {
            writeBytes(
                riff(
                    "fmt " to fmtChunk(format = 3, sampleRate = 48_000, bits = 32),
                    "data" to ByteArray(64),
                ),
            )
        }
        assertNull(WavFormat.parse(float))

        val oddBits = File(dir, "12bit.wav").apply {
            writeBytes(riff("fmt " to fmtChunk(bits = 12), "data" to ByteArray(64)))
        }
        assertNull(WavFormat.parse(oddBits))

        val noData = File(dir, "nodata.wav").apply {
            writeBytes(riff("fmt " to fmtChunk()))
        }
        assertNull(WavFormat.parse(noData))

        val noFmt = File(dir, "nofmt.wav").apply {
            writeBytes(riff("data" to ByteArray(64)))
        }
        assertNull(WavFormat.parse(noFmt))

        val zeroRate = File(dir, "zerorate.wav").apply {
            writeBytes(riff("fmt " to fmtChunk(sampleRate = 0), "data" to ByteArray(64)))
        }
        assertNull(WavFormat.parse(zeroRate))

        val truncatedFmt = File(dir, "truncated.wav").apply {
            writeBytes(
                byteArrayOf('R'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 'F'.code.toByte()) +
                    le32(10) +
                    "WAVE".toByteArray(Charsets.US_ASCII) +
                    "fmt ".toByteArray(Charsets.US_ASCII) +
                    le32(16) +
                    byteArrayOf(1, 0),
            )
        }
        assertNull(WavFormat.parse(truncatedFmt))
    }

    @Test
    fun slice_writesCanonicalHeaderAndCopiesFrameAlignedRange() {
        val data = ByteArray(176_400) { (it % 251).toByte() }
        val source = File(dir, "two-seconds.wav").apply {
            writeBytes(WavFormat.header(data.size.toLong(), 44_100) + data)
        }
        val target = File(dir, "clip.wav")

        assertTrue(WavFormat.slice(source, 500L, 1_500L, target))

        val info = WavFormat.parse(target)
        assertEquals(44_100, info?.sampleRate)
        assertEquals(1, info?.channels)
        assertEquals(16, info?.bitsPerSample)
        assertEquals(88_200L, info?.dataSize)
        assertEquals(1_000L, info?.durationMs())
        assertEquals(WavFormat.HEADER_SIZE + 88_200L, target.length())
        val bytes = target.readBytes()
        assertEquals("RIFF", String(bytes, 0, 4, Charsets.US_ASCII))
        assertContentEquals(data.copyOfRange(44_100, 44_100 + 88_200), bytes.copyOfRange(44, bytes.size))
        assertEquals(WavFormat.HEADER_SIZE + 176_400, source.length().toInt(), "source is untouched")
    }

    @Test
    fun slice_snapsToSampleFramesPreservesStereoAndClampsToData() {
        val data = ByteArray(3_200) { (it % 127).toByte() }
        val source = File(dir, "stereo.wav").apply {
            writeBytes(riff("fmt " to fmtChunk(channels = 2, sampleRate = 8_000, bits = 16), "data" to data))
        }

        val half = File(dir, "half.wav")
        assertTrue(WavFormat.slice(source, 0L, 50L, half))
        val halfInfo = WavFormat.parse(half)
        assertEquals(2, halfInfo?.channels)
        assertEquals(4, halfInfo?.blockAlign)
        assertEquals(1_600L, halfInfo?.dataSize)
        assertEquals(50L, halfInfo?.durationMs())

        val odd = File(dir, "odd.wav")
        assertTrue(WavFormat.slice(source, 1L, 3L, odd))
        assertEquals(64L, WavFormat.parse(odd)?.dataSize, "1 ms = 32 bytes, 3 ms = 96 bytes")

        val tail = File(dir, "tail.wav")
        assertTrue(WavFormat.slice(source, 99L, 500L, tail))
        assertEquals(32L, WavFormat.parse(tail)?.dataSize, "end beyond the data chunk is clamped")
    }

    @Test
    fun slice_rejectsNonPcmEmptySelectionsAndMissingFiles() {
        val source = File(dir, "tone.wav").apply {
            writeBytes(WavFormat.header(8_820L, 44_100) + ByteArray(8_820))
        }
        val target = File(dir, "out.wav")

        assertFalse(WavFormat.slice(File(dir, "missing.wav"), 0L, 50L, target))
        assertFalse(WavFormat.slice(source, 0L, 0L, target))
        assertFalse(WavFormat.slice(source, 80L, 20L, target))
        assertFalse(WavFormat.slice(File(dir, "notes.wav").apply { writeText("plain text") }, 0L, 50L, target))
        assertFalse(target.exists(), "rejected slices leave no target file")
    }
}
