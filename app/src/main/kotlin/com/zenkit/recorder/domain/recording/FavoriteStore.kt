package com.zenkit.recorder.domain.recording

/** Persists which recordings are starred (favorites), keyed by audio file name. */
interface FavoriteStore {
    fun load(): Set<String>

    fun save(fileNames: Set<String>)
}
