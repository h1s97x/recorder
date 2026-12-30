package com.zenkit.recorder.data

import android.content.Context
import com.zenkit.recorder.domain.recording.FavoriteStore

/** Stores starred recording file names in private shared preferences. */
class SharedPrefsFavoriteStore(context: Context) : FavoriteStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): Set<String> = prefs.getStringSet(KEY_FAVORITES, null)?.toSet() ?: emptySet()

    override fun save(fileNames: Set<String>) {
        // Store a defensive copy: SharedPreferences must not be handed a set that may still change.
        prefs.edit().putStringSet(KEY_FAVORITES, fileNames.toSet()).apply()
    }

    companion object {
        const val PREFS_NAME = "library_prefs"
        const val KEY_FAVORITES = "favorite_files"
    }
}
