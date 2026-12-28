package com.zenkit.recorder.domain.recording

/** Library query helpers: newest-first ordering and case-insensitive title search. */
object RecordingQuery {
    fun sortByNewest(recordings: List<Recording>): List<Recording> =
        recordings.sortedWith(
            compareByDescending<Recording> { it.createdAtMillis }.thenByDescending { it.title },
        )

    fun filter(recordings: List<Recording>, query: String): List<Recording> {
        val keyword = query.trim()
        val sorted = sortByNewest(recordings)
        if (keyword.isEmpty()) return sorted
        return sorted.filter {
            it.title.contains(keyword, ignoreCase = true) || it.fileName.contains(keyword, ignoreCase = true)
        }
    }
}
