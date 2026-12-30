package com.zenkit.recorder.data

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.zenkit.recorder.domain.recording.WavFormat
import java.io.File
import java.io.RandomAccessFile
import kotlin.concurrent.thread
import kotlin.math.abs

/**
 * [AudioRecord]-backed engine writing uncompressed 16-bit mono PCM into a WAV file. The header is
 * reserved on [start] and rewritten with the final data size on [stop]; [pause]/[resume] stop and
 * restart the recorder so the data chunk stays contiguous. Crash leftovers (a `.wav.part` with a
 * zero-sized data field) remain readable by [WavFormat.parse].
 */
class WavAudioRecorderEngine(
    private val sampleRate: Int = DEFAULT_SAMPLE_RATE,
) : AudioRecorderEngine {

    private val stateLock = Any()
    private val outputLock = Any()
    private var record: AudioRecord? = null
    private var thread: Thread? = null
    private var output: RandomAccessFile? = null

    @Volatile
    private var running = false

    @Volatile
    private var paused = false

    @Volatile
    private var writtenBytes = 0L

    @Volatile
    private var peakAmplitude = 0

    @SuppressLint("MissingPermission")
    override fun start(outputPath: String) {
        val minBuffer = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBuffer <= 0) throw IllegalStateException("Sample rate $sampleRate is not supported")
        val bufferBytes = maxOf(minBuffer * 2, MIN_BUFFER_BYTES)
        val recorder = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufferBytes,
        )
        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            throw IllegalStateException("AudioRecord could not be initialized")
        }
        val file = File(outputPath)
        file.parentFile?.mkdirs()
        val raf = try {
            RandomAccessFile(file, "rw").also {
                it.setLength(0L)
                it.write(WavFormat.header(0L, sampleRate))
            }
        } catch (t: Throwable) {
            recorder.release()
            throw t
        }
        try {
            recorder.startRecording()
        } catch (t: Throwable) {
            runCatching { raf.close() }
            runCatching { file.delete() }
            recorder.release()
            throw t
        }
        record = recorder
        output = raf
        writtenBytes = 0L
        peakAmplitude = 0
        paused = false
        running = true
        thread = thread(name = "wav-recorder", start = true) { captureLoop(recorder, raf, bufferBytes) }
    }

    private fun captureLoop(recorder: AudioRecord, raf: RandomAccessFile, bufferBytes: Int) {
        val shorts = ShortArray(maxOf(bufferBytes / 2, MIN_SHORTS_PER_READ))
        val bytes = ByteArray(shorts.size * 2)
        try {
            while (running) {
                if (paused) {
                    Thread.sleep(IDLE_POLL_MS)
                    continue
                }
                val read = recorder.read(shorts, 0, shorts.size)
                if (read <= 0) {
                    if (!running) break
                    if (paused || read == AudioRecord.ERROR_INVALID_OPERATION) {
                        Thread.sleep(IDLE_POLL_MS)
                        continue
                    }
                    if (read == AudioRecord.ERROR_DEAD_OBJECT || read == AudioRecord.ERROR) break
                    Thread.sleep(IDLE_POLL_MS)
                    continue
                }
                var peak = peakAmplitude
                var byteIndex = 0
                for (index in 0 until read) {
                    val sample = shorts[index].toInt()
                    val magnitude = if (sample == Short.MIN_VALUE.toInt()) PEAK_FULL_SCALE else abs(sample)
                    if (magnitude > peak) peak = magnitude
                    bytes[byteIndex++] = (sample and 0xFF).toByte()
                    bytes[byteIndex++] = ((sample shr 8) and 0xFF).toByte()
                }
                peakAmplitude = peak
                synchronized(outputLock) {
                    raf.write(bytes, 0, byteIndex)
                    writtenBytes += byteIndex
                }
            }
        } catch (_: Throwable) {
            // stop()/release() can interrupt a blocking read: the caller inspects writtenBytes.
        }
    }

    override fun pause() {
        synchronized(stateLock) {
            if (!running || paused) return
            paused = true
            runCatching { record?.stop() }
        }
    }

    override fun resume() {
        synchronized(stateLock) {
            if (!running || !paused) return
            if (runCatching { record?.startRecording() }.isSuccess) {
                paused = false
            }
        }
    }

    override fun stop() {
        val recorder: AudioRecord?
        val worker: Thread?
        synchronized(stateLock) {
            running = false
            paused = false
            recorder = record
            worker = thread
            record = null
            thread = null
        }
        runCatching { recorder?.stop() }
        if (worker != null && worker !== Thread.currentThread()) {
            runCatching { worker.join(STOP_JOIN_TIMEOUT_MS) }
        }
        runCatching { recorder?.release() }
        val raf = output
        output = null
        var totalBytes = 0L
        if (raf != null) {
            try {
                synchronized(outputLock) {
                    totalBytes = writtenBytes
                    raf.seek(0L)
                    raf.write(WavFormat.header(totalBytes, sampleRate))
                }
            } finally {
                runCatching { raf.close() }
            }
        }
        if (totalBytes <= 0L) throw IllegalStateException("No audio data was recorded")
    }

    override fun release() {
        val recorder: AudioRecord?
        val worker: Thread?
        synchronized(stateLock) {
            running = false
            paused = false
            recorder = record
            worker = thread
            record = null
            thread = null
        }
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        if (worker != null && worker !== Thread.currentThread()) {
            runCatching { worker.join(STOP_JOIN_TIMEOUT_MS) }
        }
        val raf = output
        output = null
        if (raf != null) {
            synchronized(outputLock) { runCatching { raf.close() } }
        }
    }

    override fun maxAmplitude(): Int {
        val peak = peakAmplitude
        peakAmplitude = 0
        return peak
    }

    companion object {
        const val DEFAULT_SAMPLE_RATE = 44_100
        private const val MIN_BUFFER_BYTES = 4_096
        private const val MIN_SHORTS_PER_READ = 1_024
        private const val IDLE_POLL_MS = 10L
        private const val STOP_JOIN_TIMEOUT_MS = 1_500L
        private const val PEAK_FULL_SCALE = 32_768
    }
}
