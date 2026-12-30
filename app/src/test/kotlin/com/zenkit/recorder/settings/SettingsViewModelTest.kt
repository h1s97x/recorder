package com.zenkit.recorder.settings

import com.zenkit.recorder.domain.recording.RecordingDurationLimit
import com.zenkit.recorder.domain.recording.RecordingFormat
import com.zenkit.recorder.domain.recording.RecordingQuality
import com.zenkit.recorder.domain.recording.RecordingSampleRate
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
        val stored = RecordingSettings(
            quality = RecordingQuality.HIGH,
            durationLimit = RecordingDurationLimit.MIN_30,
            format = RecordingFormat.WAV,
            sampleRate = RecordingSampleRate.HZ_48000,
        )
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
    fun setFormat_updatesStateAndPersists() {
        val store = FakeStore()
        val viewModel = SettingsViewModel(store)

        viewModel.setFormat(RecordingFormat.WAV)

        assertEquals(RecordingFormat.WAV, viewModel.settings.value.format)
        assertEquals(listOf(RecordingSettings(format = RecordingFormat.WAV)), store.saved)
        assertEquals(RecordingFormat.WAV, store.stored.format)
    }

    @Test
    fun setSampleRate_updatesStateAndPersists() {
        val store = FakeStore()
        val viewModel = SettingsViewModel(store)

        viewModel.setSampleRate(RecordingSampleRate.HZ_48000)

        assertEquals(RecordingSampleRate.HZ_48000, viewModel.settings.value.sampleRate)
        assertEquals(listOf(RecordingSettings(sampleRate = RecordingSampleRate.HZ_48000)), store.saved)
        assertEquals(RecordingSampleRate.HZ_48000, store.stored.sampleRate)
    }

    @Test
    fun choosingTheSameValue_doesNotWriteAgain() {
        val store = FakeStore()
        val viewModel = SettingsViewModel(store)

        viewModel.setQuality(RecordingQuality.STANDARD)
        viewModel.setDurationLimit(RecordingDurationLimit.UNLIMITED)
        viewModel.setFormat(RecordingFormat.M4A)
        viewModel.setSampleRate(RecordingSampleRate.HZ_44100)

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
