package com.zenkit.recorder.domain.recording

import java.io.InputStream

/**
 * A reserved target for a new recording. The recorder writes to [tempFilePath] first and only
 * promotes it to [filePath] once stop() succeeded, so partial files never show up in the library.
 */
data class RecordingDraft(
    val title: String,
    val fileName: String,
    val filePath: String,
    val tempFilePath: String,
)

sealed interface RenameResult {
    data class Success(val recording: Recording) : RenameResult
    data class Invalid(val error: NameError) : RenameResult
    data object NotFound : RenameResult
    data object Failed : RenameResult
}

/**
 * A leftover `.part` draft found in the library directory after a crash or process kill.
 * [tempFileName] is the unfinished file on disk; [targetFileName] was the originally reserved name.
 */
data class PendingRecording(
    val tempFileName: String,
    val targetFileName: String,
    val title: String,
    val sizeBytes: Long,
    val modifiedAtMillis: Long,
)

/**
 * A recording that was moved to the recycle bin ("Recently deleted"). [fileName] is its name
 * inside the bin; [deletedAtMillis] is when it was moved there and [createdAtMillis] keeps the
 * original recording time so a restore brings it back unchanged.
 */
data class TrashedRecording(
    val fileName: String,
    val title: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val deletedAtMillis: Long,
    val createdAtMillis: Long,
)

/** Storage abstraction for recordings; implemented by a file-backed store and fakes in tests. */
interface RecordingRepository {
    /** All saved recordings, newest first. */
    suspend fun loadAll(): List<Recording>

    /**
     * Reserves a unique default title and output paths for a recording starting at [timestampMillis].
     * [extension] selects the container/format of the reserved file (defaults to `.m4a`).
     */
    fun createDraft(timestampMillis: Long, extension: String = RecordingNaming.EXTENSION): RecordingDraft

    suspend fun rename(fileName: String, newTitle: String): RenameResult

    /** Moves [fileName] to the recycle bin; it can be restored until purged. */
    suspend fun delete(fileName: String): Boolean

    /**
     * Copies an external audio stream into the library as a new recording.
     * [open] is called once to obtain the source stream; [displayName] is used to derive the title.
     * Returns null when the copy failed or produced an empty file.
     */
    suspend fun importAudio(displayName: String?, open: () -> InputStream, timestampMillis: Long): Recording?

    /** Unfinished `.part` drafts left behind by an interrupted recording or import; newest first. */
    suspend fun pendingDrafts(): List<PendingRecording> = emptyList()

    /**
     * Promotes [draft] into the library under a unique title, carrying its waveform sidecar along.
     * Returns null when the temp file is missing, empty or cannot be moved; the temp stays untouched.
     */
    suspend fun recoverDraft(draft: PendingRecording): Recording? = null

    /** Deletes the temp file (and its sidecars) of [draft]; true when the temp file was removed. */
    suspend fun discardDraft(draft: PendingRecording): Boolean = false

    /**
     * Cuts `[startMs, endMs]` out of [fileName] into a new recording while keeping the original.
     * The copy gets a unique title, a sliced waveform sidecar and markers re-based to its start.
     */
    suspend fun trim(fileName: String, startMs: Long, endMs: Long): TrimResult = TrimResult.Failed

    /** Recordings currently in the recycle bin, most recently deleted first. */
    suspend fun loadTrash(): List<TrashedRecording> = emptyList()

    /**
     * Moves a trashed recording back into the library, preferring its original name when free.
     * Returns false when the entry is missing or cannot be moved.
     */
    suspend fun restoreFromTrash(fileName: String): Boolean = false

    /** Permanently removes one entry from the recycle bin; true when it was removed. */
    suspend fun deleteFromTrash(fileName: String): Boolean = false

    /** Permanently removes every entry in the recycle bin; returns how many were removed. */
    suspend fun emptyTrash(): Int = 0

    /**
     * Permanently removes entries that were deleted more than [retentionMillis] before [nowMillis].
     * Returns how many were removed.
     */
    suspend fun purgeTrash(nowMillis: Long, retentionMillis: Long = TRASH_RETENTION_MILLIS): Int = 0

    companion object {
        /** How long a deleted recording stays restorable in the recycle bin. */
        const val TRASH_RETENTION_DAYS = 30
        const val TRASH_RETENTION_MILLIS = TRASH_RETENTION_DAYS * 24L * 60 * 60 * 1000
    }
}
