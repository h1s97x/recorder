package com.zenkit.recorder.data

import com.zenkit.recorder.domain.recording.NameError
import com.zenkit.recorder.domain.recording.NameValidation
import com.zenkit.recorder.domain.recording.Recording
import com.zenkit.recorder.domain.recording.RecordingDraft
import com.zenkit.recorder.domain.recording.RecordingNaming
import com.zenkit.recorder.domain.recording.RecordingQuery
import com.zenkit.recorder.domain.recording.RecordingRepository
import com.zenkit.recorder.domain.recording.RenameResult
import java.io.File

/**
 * File-backed [RecordingRepository]. Pure JVM (no Android APIs) so it can be unit tested directly.
 * Recordings live as `*.m4a` files directly inside [dir]; the title is derived from the file name.
 */
class FileRecordingStore(
    private val dir: File,
    private val titlePrefix: String = RecordingNaming.DEFAULT_PREFIX,
    private val durationProbe: (File) -> Long = { 0L },
) : RecordingRepository {

    override suspend fun loadAll(): List<Recording> {
        val files = recordingFiles() ?: return emptyList()
        val recordings = files.mapNotNull { file ->
            if (file.length() <= 0L) null else toRecording(file)
        }
        return RecordingQuery.sortByNewest(recordings)
    }

    override fun createDraft(timestampMillis: Long): RecordingDraft {
        dir.mkdirs()
        val base = RecordingNaming.defaultTitle(timestampMillis, prefix = titlePrefix)
        val title = RecordingNaming.uniqueTitle(base, existingTitles())
        val fileName = RecordingNaming.fileNameFor(title)
        val target = File(dir, fileName)
        val temp = File(dir, "$fileName$TEMP_SUFFIX")
        return RecordingDraft(
            title = title,
            fileName = fileName,
            filePath = target.absolutePath,
            tempFilePath = temp.absolutePath,
        )
    }

    override suspend fun rename(fileName: String, newTitle: String): RenameResult {
        val files = recordingFiles() ?: return RenameResult.NotFound
        val source = files.firstOrNull { it.name == fileName } ?: return RenameResult.NotFound
        val currentTitle = RecordingNaming.titleFor(source.name)
        return when (val validation = RecordingNaming.validate(newTitle, existingTitles(), currentTitle)) {
            is NameValidation.Invalid -> RenameResult.Invalid(validation.error)
            is NameValidation.Valid -> {
                val title = validation.title
                if (title == currentTitle) return RenameResult.Success(toRecording(source))
                val target = File(dir, RecordingNaming.fileNameFor(title))
                if (target.exists()) return RenameResult.Invalid(NameError.DUPLICATE)
                if (source.renameTo(target)) RenameResult.Success(toRecording(target)) else RenameResult.Failed
            }
        }
    }

    override suspend fun delete(fileName: String): Boolean {
        val file = File(dir, fileName)
        if (!file.isFile) return false
        return file.delete()
    }

    private fun recordingFiles(): List<File>? =
        dir.listFiles { file -> file.isFile && file.name.endsWith(RecordingNaming.EXTENSION) }
            ?.toList()

    private fun existingTitles(): Set<String> =
        recordingFiles()?.map { RecordingNaming.titleFor(it.name) }?.toSet() ?: emptySet()

    private fun toRecording(file: File): Recording {
        val duration = runCatching { durationProbe(file) }.getOrDefault(0L).coerceAtLeast(0L)
        return Recording(
            fileName = file.name,
            title = RecordingNaming.titleFor(file.name),
            durationMs = duration,
            sizeBytes = file.length(),
            createdAtMillis = file.lastModified(),
            filePath = file.absolutePath,
        )
    }

    companion object {
        const val TEMP_SUFFIX = ".part"
    }
}
