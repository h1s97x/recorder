package com.zenkit.recorder.settings

import com.zenkit.recorder.domain.recording.RecordingDurationLimit
import com.zenkit.recorder.domain.recording.RecordingQuality
import com.zenkit.recorder.domain.recording.RecordingSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SettingsViewModelTest {

    private class FakeStore(
        var stored: RecordingSettings = RecordingSettings(),
        var loadError: Throwable? = null,
        var saveError: Throwable? = null,
    ) : RecordingSettingsStore {
        val saved = mutableListOf<RecordingSettings>()

        override fun load(): RecordingSettings {
            loadError?.let { throw it }
            return stored
        }

        override fun save(settings: RecordingSettings) {
            saved += settings
            saveError?.let { throw it }
            stored = settings
        }
    }

    @Test
    fun init_loadsStoredSettings() {
        val stored = RecordingSettings(RecordingQuality.HIGH, RecordingDurationLimit.MIN_30)
        val viewModel = SettingsViewModel(FakeStore(stored = stored))

        assertEquals(stored, viewModel.settings.value)
    }

    @Test
    fun init_fallsBackToDefaultsWhenStoreThrows() {
        val store = FakeStore(loadError = IllegalStateException("corrupt prefs"))
        val viewModel = SettingsViewModel(store)

        assertEquals(RecordingSettings(), viewModel.settings.value)
    }

    @Test
    fun setQuality_updatesStateAndPersists() {
        val store = FakeStore()
        val viewModel = SettingsViewModel(store)

        viewModel.setQuality(RecordingQuality.HIGH)

        assertEquals(RecordingQuality.HIGH, viewModel.settings.value.quality)
        assertEquals(listOf(RecordingSettings(quality = RecordingQuality.HIGH)), store.saved)
        assertEquals(RecordingQuality.HIGH, store.stored.quality)
    }

    @Test
    fun setDurationLimit_updatesStateAndPersists() {
        val store = FakeStore()
        val viewModel = SettingsViewModel(store)

        viewModel.setDurationLimit(RecordingDurationLimit.MIN_10)

        assertEquals(RecordingDurationLimit.MIN_10, viewModel.settings.value.durationLimit)
        assertEquals(listOf(RecordingSettings(durationLimit = RecordingDurationLimit.MIN_10)), store.saved)
    }

    @Test
    fun choosingTheSameValue_doesNotWriteAgain() {
        val store = FakeStore()
        val viewModel = SettingsViewModel(store)

        viewModel.setQuality(RecordingQuality.STANDARD)
        viewModel.setDurationLimit(RecordingDurationLimit.UNLIMITED)

        assertTrue(store.saved.isEmpty())
    }

    @Test
    fun saveFailure_stillKeepsChoiceInMemory() {
        val store = FakeStore(saveError = IllegalStateException("disk full"))
        val viewModel = SettingsViewModel(store)

        viewModel.setDurationLimit(RecordingDurationLimit.MIN_5)

        assertEquals(RecordingDurationLimit.MIN_5, viewModel.settings.value.durationLimit)
        assertEquals(1, store.saved.size)
    }
}
