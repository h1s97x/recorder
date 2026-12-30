package com.zenkit.recorder.data

import android.content.Context
import com.zenkit.recorder.domain.recording.RecordingSort
import com.zenkit.recorder.domain.recording.RecordingSortStore

/** Stores the library sort order in private shared preferences. */
class SharedPrefsRecordingSortStore(context: Context) : RecordingSortStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): RecordingSort = RecordingSort.fromName(prefs.getString(KEY_SORT, null))

    override fun save(sort: RecordingSort) {
        prefs.edit().putString(KEY_SORT, sort.name).apply()
    }

    companion object {
        const val PREFS_NAME = "library_prefs"
        const val KEY_SORT = "sort_mode"
    }
}
