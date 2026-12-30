package com.zenkit.recorder.data

import com.zenkit.recorder.domain.recording.AudioTrimmer
import com.zenkit.recorder.domain.recording.NameError
import com.zenkit.recorder.domain.recording.NameValidation
import com.zenkit.recorder.domain.recording.PendingRecording
import com.zenkit.recorder.domain.recording.Recording
import com.zenkit.recorder.domain.recording.RecordingDraft
import com.zenkit.recorder.domain.recording.RecordingMarkers
import com.zenkit.recorder.domain.recording.RecordingNaming
import com.zenkit.recorder.domain.recording.RecordingQuery
import com.zenkit.recorder.domain.recording.RecordingRepository
import com.zenkit.recorder.domain.recording.RenameResult
import com.zenkit.recorder.domain.recording.TrashedRecording
import com.zenkit.recorder.domain.recording.TrimError
import com.zenkit.recorder.domain.recording.TrimMath
import com.zenkit.recorder.domain.recording.TrimResult
import com.zenkit.recorder.domain.recording.Waveform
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
    private val trimmer: AudioTrimmer? = null,
    private val trimSuffix: String = DEFAULT_TRIM_SUFFIX,
) : RecordingRepository {

    private val trashDir = File(dir, TRASH_DIR_NAME)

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

    override fun createDraft(timestampMillis: Long, extension: String): RecordingDraft {
        dir.mkdirs()
        val base = RecordingNaming.defaultTitle(timestampMillis, prefix = titlePrefix)
        val title = RecordingNaming.uniqueTitle(base, existingTitles())
        val targetExtension = extension.takeIf { it.startsWith(".") && it.length > 1 } ?: RecordingNaming.EXTENSION
        val fileName = RecordingNaming.fileNameFor(title, targetExtension)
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
                        MarkerSidecar.rename(dir, source.name, target.name)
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
        moveToTrash(file)
    }

    override suspend fun loadTrash(): List<TrashedRecording> = withContext(Dispatchers.IO) {
        val context = currentCoroutineContext()
        val files = trashFiles() ?: return@withContext emptyList()
        files.mapNotNull { file ->
            context.ensureActive()
            if (file.length() <= 0L) return@mapNotNull null
            val meta = readTrashMeta(file.name)
            val deletedAt = file.lastModified()
            val duration = runCatching { durationProbe(file) }.getOrDefault(0L).coerceAtLeast(0L)
            TrashedRecording(
                fileName = file.name,
                title = RecordingNaming.titleFor(meta.originalFileName ?: file.name),
                durationMs = duration,
                sizeBytes = file.length(),
                deletedAtMillis = deletedAt,
                createdAtMillis = meta.createdAtMillis ?: deletedAt,
            )
        }.sortedWith(compareByDescending<TrashedRecording> { it.deletedAtMillis }.thenByDescending { it.title })
    }

    override suspend fun restoreFromTrash(fileName: String): Boolean = withContext(Dispatchers.IO) {
        if (!isLibraryFileName(fileName)) return@withContext false
        val source = File(trashDir, fileName)
        if (!source.isFile) return@withContext false
        val meta = readTrashMeta(fileName)
        val originalName = meta.originalFileName ?: fileName
        val extension = RecordingNaming.extensionFor(originalName)
        val title = RecordingNaming.uniqueTitle(RecordingNaming.titleFor(originalName), existingTitles())
        val target = File(dir, RecordingNaming.fileNameFor(title, extension))
        if (target.exists() || !source.renameTo(target)) return@withContext false
        runCatching { target.setLastModified(meta.createdAtMillis ?: System.currentTimeMillis()) }
        File(trashDir, fileName + TRASH_META_SUFFIX).delete()
        moveSidecar(trashDir, dir, fileName, target.name, WaveformSidecar.SUFFIX)
        moveSidecar(trashDir, dir, fileName, target.name, MarkerSidecar.SUFFIX)
        true
    }

    override suspend fun deleteFromTrash(fileName: String): Boolean = withContext(Dispatchers.IO) {
        if (!isLibraryFileName(fileName)) return@withContext false
        val file = File(trashDir, fileName)
        if (!file.isFile) return@withContext false
        deleteTrashFiles(file)
    }

    override suspend fun emptyTrash(): Int = withContext(Dispatchers.IO) {
        val files = trashFiles() ?: return@withContext 0
        files.count { deleteTrashFiles(it) }
    }

    override suspend fun purgeTrash(nowMillis: Long, retentionMillis: Long): Int = withContext(Dispatchers.IO) {
        if (retentionMillis <= 0L) return@withContext 0
        val files = trashFiles() ?: return@withContext 0
        val cutoff = nowMillis - retentionMillis
        files.count { file -> file.lastModified() < cutoff && deleteTrashFiles(file) }
    }

    /** Moves a library file and its sidecars into [trashDir] under the original or a unique name. */
    private fun moveToTrash(file: File): Boolean {
        if (!trashDir.exists() && !trashDir.mkdirs()) return false
        val originalCreatedAt = file.lastModified()
        val takenTitles = trashFiles().orEmpty().mapTo(HashSet()) { RecordingNaming.titleFor(it.name) }
        val title = RecordingNaming.uniqueTitle(RecordingNaming.titleFor(file.name), takenTitles)
        val targetName = RecordingNaming.fileNameFor(title, RecordingNaming.extensionFor(file.name))
        val target = File(trashDir, targetName)
        if (target.exists() || !file.renameTo(target)) return false
        runCatching { target.setLastModified(System.currentTimeMillis()) }
        writeTrashMeta(targetName, createdAtMillis = originalCreatedAt, originalFileName = file.name)
        moveSidecar(dir, trashDir, file.name, targetName, WaveformSidecar.SUFFIX)
        moveSidecar(dir, trashDir, file.name, targetName, MarkerSidecar.SUFFIX)
        return true
    }

    private fun deleteTrashFiles(file: File): Boolean {
        val deleted = file.delete()
        if (deleted) {
            File(trashDir, file.name + TRASH_META_SUFFIX).delete()
            WaveformSidecar.delete(trashDir, file.name)
            MarkerSidecar.delete(trashDir, file.name)
        }
        return deleted
    }

    private fun trashFiles(): List<File>? =
        trashDir.listFiles { file -> file.isFile && RecordingNaming.isAudioFile(file.name) }?.toList()

    private fun moveSidecar(fromDir: File, toDir: File, fromAudioName: String, toAudioName: String, suffix: String) {
        val source = File(fromDir, fromAudioName + suffix)
        if (!source.isFile) return
        runCatching {
            val target = File(toDir, toAudioName + suffix)
            if (target.exists()) target.delete()
            if (!source.renameTo(target)) source.delete()
        }
    }

    /** Restoring metadata: the recording time and the original library name, when known. */
    private data class TrashMeta(val createdAtMillis: Long?, val originalFileName: String?)

    private fun writeTrashMeta(trashFileName: String, createdAtMillis: Long, originalFileName: String) {
        runCatching {
            File(trashDir, trashFileName + TRASH_META_SUFFIX).writeText("$createdAtMillis\n$originalFileName")
        }
    }

    private fun readTrashMeta(trashFileName: String): TrashMeta {
        val lines = runCatching {
            File(trashDir, trashFileName + TRASH_META_SUFFIX).takeIf { it.isFile }?.readText()?.lines()
        }.getOrNull() ?: return TrashMeta(null, null)
        val createdAt = lines.getOrNull(0)?.trim()?.toLongOrNull()
        val original = lines.getOrNull(1)?.trim()?.takeIf { isLibraryFileName(it) }
        return TrashMeta(createdAt, original)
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
        val title = RecordingNaming.uniqueTitle(
            RecordingNaming.titleFor(base),
            existingTitles(excludeDraftFileName = draft.tempFileName),
        )
        val target = File(dir, RecordingNaming.fileNameFor(title, extension))
        if (target.exists() || !temp.renameTo(target)) return@withContext null
        WaveformSidecar.rename(dir, draft.tempFileName, target.name)
        MarkerSidecar.rename(dir, draft.tempFileName, target.name)
        toRecording(target)
    }

    override suspend fun discardDraft(draft: PendingRecording): Boolean = withContext(Dispatchers.IO) {
        if (!isDraftFileName(draft.tempFileName)) return@withContext false
        val temp = File(dir, draft.tempFileName)
        if (!temp.isFile) return@withContext false
        val deleted = temp.delete()
        if (deleted) {
            WaveformSidecar.delete(dir, draft.tempFileName)
            MarkerSidecar.delete(dir, draft.tempFileName)
        }
        deleted
    }

    override suspend fun trim(fileName: String, startMs: Long, endMs: Long): TrimResult = withContext(Dispatchers.IO) {
        if (!isLibraryFileName(fileName)) return@withContext TrimResult.Invalid(TrimError.NOT_FOUND)
        val source = File(dir, fileName)
        if (!source.isFile) return@withContext TrimResult.Invalid(TrimError.NOT_FOUND)
        if (!RecordingNaming.isTrimmable(fileName)) {
            return@withContext TrimResult.Invalid(TrimError.UNSUPPORTED_FORMAT)
        }
        val cutter = trimmer ?: return@withContext TrimResult.Failed
        val duration = runCatching { durationProbe(source) }.getOrDefault(0L).coerceAtLeast(0L)
        if (duration <= 0L) return@withContext TrimResult.Failed
        val selection = TrimMath.normalize(startMs, endMs, duration)
        if (!TrimMath.isTrimmable(selection.startMs, selection.endMs, duration)) {
            return@withContext TrimResult.Invalid(TrimError.TOO_SHORT)
        }
        val base = RecordingNaming.titleFor(fileName)
        val title = RecordingNaming.trimTitle(base, trimSuffix, existingTitles())
        val extension = RecordingNaming.extensionFor(fileName)
        val target = File(dir, RecordingNaming.fileNameFor(title, extension))
        if (target.exists()) return@withContext TrimResult.Failed
        val temp = File(dir, "${target.name}$TEMP_SUFFIX")
        val ok = try {
            cutter.trim(source, selection.startMs, selection.endMs, temp) && temp.length() > 0L
        } catch (_: Throwable) {
            false
        }
        if (!ok || target.exists() || !temp.renameTo(target)) {
            temp.delete()
            return@withContext TrimResult.Failed
        }
        val levels = WaveformSidecar.read(dir, fileName)
        if (!levels.isNullOrEmpty()) {
            val sliced = Waveform.sliceRange(levels, selection.startMs, selection.endMs, duration)
            if (sliced.isNotEmpty()) WaveformSidecar.write(dir, target.name, sliced)
        }
        val markers = RecordingMarkers.within(MarkerSidecar.read(dir, fileName), selection.startMs, selection.endMs)
        if (markers.isNotEmpty()) MarkerSidecar.write(dir, target.name, markers)
        TrimResult.Success(toRecording(target))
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
            existingTitles = existingTitles(includeDrafts = false),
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

    /**
     * Titles in use, including targets of leftover drafts so a new recording never clobbers them.
     * [excludeDraftFileName] ignores one draft (used when recovering that draft so it can keep its
     * original name when no library file claims it); [includeDrafts] = false reserves only library
     * files, since imports should not be renamed by a stale unfinished draft.
     */
    private fun existingTitles(
        includeDrafts: Boolean = true,
        excludeDraftFileName: String? = null,
    ): Set<String> {
        val files = dir.listFiles { file ->
            file.isFile &&
                (RecordingNaming.isAudioFile(file.name) || (includeDrafts && isDraftFileName(file.name)))
        } ?: return emptySet()
        return files
            .filter { it.name != excludeDraftFileName }
            .map { file ->
                val base = if (isDraftFileName(file.name)) file.name.removeSuffix(TEMP_SUFFIX) else file.name
                RecordingNaming.titleFor(base)
            }
            .toSet()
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
        const val DEFAULT_TRIM_SUFFIX = "剪辑"
        const val TRASH_DIR_NAME = ".trash"
        const val TRASH_META_SUFFIX = ".deleted"
    }
}
