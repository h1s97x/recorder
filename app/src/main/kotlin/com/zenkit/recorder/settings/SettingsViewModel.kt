package com.zenkit.recorder.settings

import androidx.lifecycle.ViewModel
import com.zenkit.recorder.domain.recording.RecordingDurationLimit
import com.zenkit.recorder.domain.recording.RecordingQuality
import com.zenkit.recorder.domain.recording.RecordingSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Holds the recording settings shown on the settings page and persists each change immediately. */
class SettingsViewModel(private val store: RecordingSettingsStore) : ViewModel() {

    private val _settings = MutableStateFlow(
        runCatching { store.load() }.getOrDefault(RecordingSettings()),
    )
    val settings: StateFlow<RecordingSettings> = _settings.asStateFlow()

    fun setQuality(quality: RecordingQuality) {
        update { it.copy(quality = quality) }
    }

    fun setDurationLimit(limit: RecordingDurationLimit) {
        update { it.copy(durationLimit = limit) }
    }

    private fun update(transform: (RecordingSettings) -> RecordingSettings) {
        val current = _settings.value
        val updated = transform(current)
        if (updated == current) return
        _settings.value = updated
        // Persisting is best-effort: the in-memory choice still applies to the next recording.
        runCatching { store.save(updated) }
    }
}
