package com.zenkit.recorder.domain.recording

/** A single saved recording file on local storage. */
data class Recording(
    val fileName: String,
    val title: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val createdAtMillis: Long,
    val filePath: String,
)
