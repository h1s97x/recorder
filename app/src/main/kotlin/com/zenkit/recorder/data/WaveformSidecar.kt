package com.zenkit.recorder.data

import com.zenkit.recorder.domain.recording.Waveform
import com.zenkit.recorder.domain.recording.WaveformSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Sidecar persistence for recorded waveforms: `<audio file name>.wave` sits next to the audio file
 * and stores comma-separated per-mille levels (see [Waveform.encode]). Pure JVM so it can be unit
 * tested directly; the `.wave` extension is not a library audio extension, so sidecars never show
 * up in the recording list.
 */
object WaveformSidecar {
    const val SUFFIX = ".wave"
    private const val TEMP_SUFFIX = ".part"

    fun fileFor(dir: File, audioFileName: String): File = File(dir, audioFileName + SUFFIX)

    /** Writes [levels] atomically via a temp file; empty levels delete any existing sidecar. */
    fun write(dir: File, audioFileName: String, levels: List<Float>): Boolean {
        val target = fileFor(dir, audioFileName)
        if (levels.isEmpty()) {
            target.delete()
            return false
        }
        val temp = File(dir, target.name + TEMP_SUFFIX)
        return try {
            dir.mkdirs()
            temp.writeText(Waveform.encode(levels))
            if (target.exists()) target.delete()
            if (temp.renameTo(target)) {
                true
            } else {
                temp.delete()
                false
            }
        } catch (_: Throwable) {
            temp.delete()
            false
        }
    }

    fun read(dir: File, audioFileName: String): List<Float>? {
        val file = fileFor(dir, audioFileName)
        if (!file.isFile) return null
        val text = runCatching { file.readText() }.getOrNull() ?: return null
        return Waveform.decode(text)
    }

    fun delete(dir: File, audioFileName: String) {
        runCatching { fileFor(dir, audioFileName).delete() }
    }

    /** Moves the sidecar along with a renamed audio file; missing sidecars are ignored. */
    fun rename(dir: File, fromAudioFileName: String, toAudioFileName: String) {
        if (fromAudioFileName == toAudioFileName) return
        val source = fileFor(dir, fromAudioFileName)
        if (!source.isFile) return
        val target = fileFor(dir, toAudioFileName)
        runCatching {
            if (target.exists()) target.delete()
            if (!source.renameTo(target)) source.delete()
        }
    }
}

/** Reads waveform sidecars from the recordings directory on the IO dispatcher. */
class FileWaveformSource(private val directory: File) : WaveformSource {
    override suspend fun load(fileName: String): List<Float>? = withContext(Dispatchers.IO) {
        WaveformSidecar.read(directory, fileName)
    }
}
