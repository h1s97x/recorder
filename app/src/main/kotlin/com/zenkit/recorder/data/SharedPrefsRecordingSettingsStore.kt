package com.zenkit.recorder.data

import android.content.Context
import com.zenkit.recorder.domain.recording.RecordingDurationLimit
import com.zenkit.recorder.domain.recording.RecordingFormat
import com.zenkit.recorder.domain.recording.RecordingQuality
import com.zenkit.recorder.domain.recording.RecordingSampleRate
import com.zenkit.recorder.domain.recording.RecordingSettings
import com.zenkit.recorder.settings.RecordingSettingsStore

/** Stores the recording settings in private shared preferences. */
class SharedPrefsRecordingSettingsStore(context: Context) : RecordingSettingsStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): RecordingSettings = RecordingSettings(
        quality = RecordingQuality.fromName(prefs.getString(KEY_QUALITY, null)),
        durationLimit = RecordingDurationLimit.fromMinutes(prefs.getInt(KEY_DURATION_LIMIT, 0)),
        format = RecordingFormat.fromName(prefs.getString(KEY_FORMAT, null)),
        sampleRate = RecordingSampleRate.fromHz(prefs.getInt(KEY_SAMPLE_RATE, 0)),
    )

    override fun save(settings: RecordingSettings) {
        prefs.edit()
            .putString(KEY_QUALITY, settings.quality.name)
            .putInt(KEY_DURATION_LIMIT, settings.durationLimit.minutes)
            .putString(KEY_FORMAT, settings.format.name)
            .putInt(KEY_SAMPLE_RATE, settings.sampleRate.hz)
            .apply()
    }

    companion object {
        const val PREFS_NAME = "recording_settings"
        const val KEY_QUALITY = "recording_quality"
        const val KEY_DURATION_LIMIT = "duration_limit_minutes"
        const val KEY_FORMAT = "recording_format"
        const val KEY_SAMPLE_RATE = "sample_rate_hz"
    }
}
