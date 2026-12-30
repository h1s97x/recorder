package com.zenkit.recorder.domain.recording

/** Ordering choices for the recording library list; persisted across launches. */
enum class RecordingSort {
    /** Most recently recorded first (the default). */
    NEWEST,

    /** Earliest recorded first. */
    OLDEST,

    /** Alphabetical by title, case-insensitive. */
    TITLE,

    /** Longest recordings first. */
    DURATION,

    /** Largest files first. */
    SIZE;

    companion object {
        /** Looks up a persisted sort by its enum name, falling back to [NEWEST]. */
        fun fromName(name: String?): RecordingSort = entries.firstOrNull { it.name == name } ?: NEWEST
    }
}

/** Persists the user's chosen library sort order across launches. */
interface RecordingSortStore {
    fun load(): RecordingSort

    fun save(sort: RecordingSort)
}

/** Library query helpers: ordering and case-insensitive title search. */
object RecordingQuery {
    fun sortByNewest(recordings: List<Recording>): List<Recording> = sort(recordings, RecordingSort.NEWEST)

    fun sort(recordings: List<Recording>, sort: RecordingSort): List<Recording> =
        when (sort) {
            RecordingSort.NEWEST ->
                recordings.sortedWith(
                    compareByDescending<Recording> { it.createdAtMillis }.thenByDescending { it.title },
                )
            RecordingSort.OLDEST ->
                recordings.sortedWith(
                    compareBy<Recording> { it.createdAtMillis }.thenBy { it.title },
                )
            RecordingSort.TITLE ->
                recordings.sortedWith(
                    compareBy<Recording> { it.title.lowercase() }.thenByDescending { it.createdAtMillis },
                )
            RecordingSort.DURATION ->
                recordings.sortedWith(
                    compareByDescending<Recording> { it.durationMs }.thenByDescending { it.createdAtMillis },
                )
            RecordingSort.SIZE ->
                recordings.sortedWith(
                    compareByDescending<Recording> { it.sizeBytes }.thenByDescending { it.createdAtMillis },
                )
        }

    fun filter(
        recordings: List<Recording>,
        query: String,
        sort: RecordingSort = RecordingSort.NEWEST,
    ): List<Recording> {
        val keyword = query.trim()
        val sorted = sort(recordings, sort)
        if (keyword.isEmpty()) return sorted
        return sorted.filter {
            it.title.contains(keyword, ignoreCase = true) || it.fileName.contains(keyword, ignoreCase = true)
        }
    }
}
