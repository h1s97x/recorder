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
}
