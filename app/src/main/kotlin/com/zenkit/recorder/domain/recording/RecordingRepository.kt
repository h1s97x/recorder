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

/** Storage abstraction for recordings; implemented by a file-backed store and fakes in tests. */
interface RecordingRepository {
    /** All saved recordings, newest first. */
    suspend fun loadAll(): List<Recording>

    /** Reserves a unique default title and output paths for a recording starting at [timestampMillis]. */
    fun createDraft(timestampMillis: Long): RecordingDraft

    suspend fun rename(fileName: String, newTitle: String): RenameResult

    suspend fun delete(fileName: String): Boolean

    /**
     * Copies an external audio stream into the library as a new recording.
     * [open] is called once to obtain the source stream; [displayName] is used to derive the title.
     * Returns null when the copy failed or produced an empty file.
     */
    suspend fun importAudio(displayName: String?, open: () -> InputStream, timestampMillis: Long): Recording?
}
