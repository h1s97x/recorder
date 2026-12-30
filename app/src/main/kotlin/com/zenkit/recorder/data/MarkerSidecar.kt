package com.zenkit.recorder.data

import com.zenkit.recorder.domain.recording.MarkerSource
import com.zenkit.recorder.domain.recording.RecordingMarkers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Sidecar persistence for recording markers: `<audio file name>.marks` sits next to the audio
 * file and stores comma-separated milliseconds (see [RecordingMarkers.encode]). Pure JVM.
 */
object MarkerSidecar {
    const val SUFFIX = ".marks"
    private const val TEMP_SUFFIX = ".part"

    fun fileFor(dir: File, audioFileName: String): File = File(dir, audioFileName + SUFFIX)

    /** Writes [markers] atomically via a temp file; an empty list deletes any existing sidecar. */
    fun write(dir: File, audioFileName: String, markers: List<Long>): Boolean {
        val target = fileFor(dir, audioFileName)
        val encoded = RecordingMarkers.encode(markers)
        if (encoded.isEmpty()) {
            target.delete()
            return false
        }
        val temp = File(dir, target.name + TEMP_SUFFIX)
        return try {
            dir.mkdirs()
            temp.writeText(encoded)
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

    fun read(dir: File, audioFileName: String): List<Long> {
        val file = fileFor(dir, audioFileName)
        if (!file.isFile) return emptyList()
        val text = runCatching { file.readText() }.getOrNull() ?: return emptyList()
        return RecordingMarkers.decode(text)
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

/** Reads marker sidecars from the recordings directory on the IO dispatcher. */
class FileMarkerSource(private val directory: File) : MarkerSource {
    override suspend fun load(fileName: String): List<Long> = withContext(Dispatchers.IO) {
        MarkerSidecar.read(directory, fileName)
    }
}
