package com.zenkit.recorder.data

import android.content.Context
import com.zenkit.recorder.domain.recording.RecordingDurationLimit
import com.zenkit.recorder.domain.recording.RecordingQuality
import com.zenkit.recorder.domain.recording.RecordingSettings
import com.zenkit.recorder.settings.RecordingSettingsStore

/** Stores the recording settings in private shared preferences. */
class SharedPrefsRecordingSettingsStore(context: Context) : RecordingSettingsStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): RecordingSettings = RecordingSettings(
        quality = RecordingQuality.fromName(prefs.getString(KEY_QUALITY, null)),
        durationLimit = RecordingDurationLimit.fromMinutes(prefs.getInt(KEY_DURATION_LIMIT, 0)),
    )

    override fun save(settings: RecordingSettings) {
        prefs.edit()
            .putString(KEY_QUALITY, settings.quality.name)
            .putInt(KEY_DURATION_LIMIT, settings.durationLimit.minutes)
            .apply()
    }

    companion object {
        const val PREFS_NAME = "recording_settings"
        const val KEY_QUALITY = "recording_quality"
        const val KEY_DURATION_LIMIT = "duration_limit_minutes"
    }
}
