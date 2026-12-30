package com.zenkit.recorder.data

import com.zenkit.recorder.domain.recording.NameError
import com.zenkit.recorder.domain.recording.NameValidation
import com.zenkit.recorder.domain.recording.PendingRecording
import com.zenkit.recorder.domain.recording.Recording
import com.zenkit.recorder.domain.recording.RecordingDraft
import com.zenkit.recorder.domain.recording.RecordingNaming
import com.zenkit.recorder.domain.recording.RecordingQuery
import com.zenkit.recorder.domain.recording.RecordingRepository
import com.zenkit.recorder.domain.recording.RenameResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream

/**
 * File-backed [RecordingRepository]. Pure JVM (no Android APIs) so it can be unit tested directly.
 * Recordings live as audio files directly inside [dir]; the title is derived from the file name.
 * Suspending operations switch to [Dispatchers.IO] because listing, probing durations and copying
 * bytes are blocking, while callers (ViewModels, importer) invoke them from the main dispatcher.
 */
class FileRecordingStore(
    private val dir: File,
    private val titlePrefix: String = RecordingNaming.DEFAULT_PREFIX,
    private val importPrefix: String = RecordingNaming.DEFAULT_IMPORT_PREFIX,
    private val durationProbe: (File) -> Long = { 0L },
) : RecordingRepository {

    override suspend fun loadAll(): List<Recording> = withContext(Dispatchers.IO) {
        val context = currentCoroutineContext()
        val files = recordingFiles() ?: return@withContext emptyList()
        val recordings = files.mapNotNull { file ->
            // Probing one file is blocking; stop a superseded scan between files.
            context.ensureActive()
            if (file.length() <= 0L) null else toRecording(file)
        }
        RecordingQuery.sortByNewest(recordings)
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

    override suspend fun rename(fileName: String, newTitle: String): RenameResult = withContext(Dispatchers.IO) {
        val files = recordingFiles() ?: return@withContext RenameResult.NotFound
        val source = files.firstOrNull { it.name == fileName } ?: return@withContext RenameResult.NotFound
        val currentTitle = RecordingNaming.titleFor(source.name)
        when (val validation = RecordingNaming.validate(newTitle, existingTitles(), currentTitle)) {
            is NameValidation.Invalid -> RenameResult.Invalid(validation.error)
            is NameValidation.Valid -> {
                val title = validation.title
                if (title == currentTitle) {
                    RenameResult.Success(toRecording(source))
                } else {
                    val extension = RecordingNaming.extensionFor(source.name)
                    val target = File(dir, RecordingNaming.fileNameFor(title, extension))
                    if (target.exists()) {
                        RenameResult.Invalid(NameError.DUPLICATE)
                    } else if (source.renameTo(target)) {
                        WaveformSidecar.rename(dir, source.name, target.name)
                        RenameResult.Success(toRecording(target))
                    } else {
                        RenameResult.Failed
                    }
                }
            }
        }
    }

    override suspend fun delete(fileName: String): Boolean = withContext(Dispatchers.IO) {
        if (!isLibraryFileName(fileName)) return@withContext false
        val file = File(dir, fileName)
        if (!file.isFile) return@withContext false
        val deleted = file.delete()
        if (deleted) WaveformSidecar.delete(dir, fileName)
        deleted
    }

    override suspend fun pendingDrafts(): List<PendingRecording> = withContext(Dispatchers.IO) {
        val context = currentCoroutineContext()
        val files = draftFiles() ?: return@withContext emptyList()
        files.mapNotNull { file ->
            context.ensureActive()
            if (file.length() <= 0L) return@mapNotNull null
            val base = file.name.removeSuffix(TEMP_SUFFIX)
            PendingRecording(
                tempFileName = file.name,
                targetFileName = base,
                title = RecordingNaming.titleFor(base),
                sizeBytes = file.length(),
                modifiedAtMillis = file.lastModified(),
            )
        }.sortedWith(compareByDescending<PendingRecording> { it.modifiedAtMillis }.thenByDescending { it.title })
    }

    override suspend fun recoverDraft(draft: PendingRecording): Recording? = withContext(Dispatchers.IO) {
        if (!isDraftFileName(draft.tempFileName)) return@withContext null
        val temp = File(dir, draft.tempFileName)
        if (!temp.isFile || temp.length() <= 0L) return@withContext null
        val base = draft.tempFileName.removeSuffix(TEMP_SUFFIX)
        val extension = RecordingNaming.extensionFor(base)
        val title = RecordingNaming.uniqueTitle(RecordingNaming.titleFor(base), existingTitles())
        val target = File(dir, RecordingNaming.fileNameFor(title, extension))
        if (target.exists() || !temp.renameTo(target)) return@withContext null
        WaveformSidecar.rename(dir, draft.tempFileName, target.name)
        toRecording(target)
    }

    override suspend fun discardDraft(draft: PendingRecording): Boolean = withContext(Dispatchers.IO) {
        if (!isDraftFileName(draft.tempFileName)) return@withContext false
        val temp = File(dir, draft.tempFileName)
        if (!temp.isFile) return@withContext false
        val deleted = temp.delete()
        if (deleted) WaveformSidecar.delete(dir, draft.tempFileName)
        deleted
    }

    /** Guards delete against foreign files, temp files and path traversal outside [dir]. */
    private fun isLibraryFileName(fileName: String): Boolean =
        fileName.isNotEmpty() && File(fileName).name == fileName && RecordingNaming.isAudioFile(fileName)

    private fun isDraftFileName(fileName: String): Boolean =
        fileName.endsWith(TEMP_SUFFIX) && isLibraryFileName(fileName.removeSuffix(TEMP_SUFFIX))

    private fun draftFiles(): List<File>? =
        dir.listFiles { file -> file.isFile && isDraftFileName(file.name) }?.toList()

    override suspend fun importAudio(
        displayName: String?,
        open: () -> InputStream,
        timestampMillis: Long,
    ): Recording? = withContext(Dispatchers.IO) {
        dir.mkdirs()
        val extension = RecordingNaming.extensionFor(displayName)
        val title = RecordingNaming.importTitle(
            displayName = displayName,
            timestampMillis = timestampMillis,
            prefix = importPrefix,
            existingTitles = existingTitles(),
        )
        val target = File(dir, RecordingNaming.fileNameFor(title, extension))
        if (target.exists()) return@withContext null
        val temp = File(dir, "${target.name}$TEMP_SUFFIX")
        try {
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

    /** Titles in use, including targets of leftover drafts so a new recording never clobbers them. */
    private fun existingTitles(): Set<String> {
        val files = dir.listFiles { file ->
            file.isFile && (RecordingNaming.isAudioFile(file.name) || isDraftFileName(file.name))
        } ?: return emptySet()
        return files.map { file ->
            val base = if (isDraftFileName(file.name)) file.name.removeSuffix(TEMP_SUFFIX) else file.name
            RecordingNaming.titleFor(base)
        }.toSet()
    }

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
