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
import java.io.InputStream

/**
 * File-backed [RecordingRepository]. Pure JVM (no Android APIs) so it can be unit tested directly.
 * Recordings live as audio files directly inside [dir]; the title is derived from the file name.
 */
class FileRecordingStore(
    private val dir: File,
    private val titlePrefix: String = RecordingNaming.DEFAULT_PREFIX,
    private val importPrefix: String = RecordingNaming.DEFAULT_IMPORT_PREFIX,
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
                val extension = RecordingNaming.extensionFor(source.name)
                val target = File(dir, RecordingNaming.fileNameFor(title, extension))
                if (target.exists()) return RenameResult.Invalid(NameError.DUPLICATE)
                if (source.renameTo(target)) RenameResult.Success(toRecording(target)) else RenameResult.Failed
            }
        }
    }

    override suspend fun delete(fileName: String): Boolean {
        if (!isLibraryFileName(fileName)) return false
        val file = File(dir, fileName)
        if (!file.isFile) return false
        return file.delete()
    }

    /** Guards delete against foreign files, temp files and path traversal outside [dir]. */
    private fun isLibraryFileName(fileName: String): Boolean =
        fileName.isNotEmpty() && File(fileName).name == fileName && RecordingNaming.isAudioFile(fileName)

    override suspend fun importAudio(
        displayName: String?,
        open: () -> InputStream,
        timestampMillis: Long,
    ): Recording? {
        dir.mkdirs()
        val extension = RecordingNaming.extensionFor(displayName)
        val title = RecordingNaming.importTitle(
            displayName = displayName,
            timestampMillis = timestampMillis,
            prefix = importPrefix,
            existingTitles = existingTitles(),
        )
        val target = File(dir, RecordingNaming.fileNameFor(title, extension))
        if (target.exists()) return null
        val temp = File(dir, "${target.name}$TEMP_SUFFIX")
        return try {
            open().use { input ->
                temp.outputStream().use { output -> input.copyTo(output) }
            }
            if (temp.length() <= 0L) {
                temp.delete()
                null
            } else if (target.exists() || !temp.renameTo(target)) {
                temp.delete()
                null
            } else {
                toRecording(target)
            }
        } catch (_: Throwable) {
            temp.delete()
            null
        }
    }

    private fun recordingFiles(): List<File>? =
        dir.listFiles { file -> file.isFile && RecordingNaming.isAudioFile(file.name) }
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
