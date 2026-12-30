package com.zenkit.recorder.settings

import com.zenkit.recorder.domain.recording.RecordingSettings

/** Persists the recording preferences chosen on the settings page. */
interface RecordingSettingsStore {
    fun load(): RecordingSettings

    fun save(settings: RecordingSettings)
}
