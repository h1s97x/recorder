package com.zenkit.recorder.data

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File

/** MediaRecorder implementation writing mono AAC (configurable sample rate and bit rate) into an MPEG-4 container. */
class AndroidMediaRecorderEngine(
    private val context: Context,
    private val bitRate: Int = BIT_RATE,
    private val sampleRate: Int = SAMPLE_RATE,
) : AudioRecorderEngine {

    private var recorder: MediaRecorder? = null

    override fun start(outputPath: String) {
        File(outputPath).parentFile?.mkdirs()
        val mr = createRecorder()
        try {
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioSamplingRate(sampleRate)
            mr.setAudioEncodingBitRate(bitRate)
            mr.setOutputFile(outputPath)
            mr.prepare()
            mr.start()
            recorder = mr
        } catch (t: Throwable) {
            runCatching { mr.reset() }
            runCatching { mr.release() }
            throw t
        }
    }

    override fun pause() {
        recorder?.pause()
    }

    override fun resume() {
        recorder?.resume()
    }

    override fun stop() {
        recorder?.stop()
    }

    override fun release() {
        val mr = recorder
        recorder = null
        runCatching { mr?.reset() }
        runCatching { mr?.release() }
    }

    override fun maxAmplitude(): Int = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)

    private fun createRecorder(): MediaRecorder =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

    companion object {
        const val SAMPLE_RATE = 44_100
        const val BIT_RATE = 128_000
    }
}
