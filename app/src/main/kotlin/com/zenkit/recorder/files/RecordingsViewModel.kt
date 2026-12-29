package com.zenkit.recorder.files

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zenkit.recorder.domain.recording.Recording
import com.zenkit.recorder.domain.recording.RecordingQuery
import com.zenkit.recorder.domain.recording.RecordingRepository
import com.zenkit.recorder.domain.recording.RenameResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Recording library: loading, search, rename, delete, importing and exporting recordings. */
class RecordingsViewModel(
    private val repository: RecordingRepository,
    private val importer: AudioImporter? = null,
    private val exporter: RecordingExporter? = null,
) : ViewModel() {

    private val _recordings = MutableStateFlow<List<Recording>>(emptyList())
    private val _query = MutableStateFlow("")
    private val _loaded = MutableStateFlow(false)
    private val _importing = MutableStateFlow(false)
    private val _exporting = MutableStateFlow(false)

    val query: StateFlow<String> = _query.asStateFlow()
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()
    val importing: StateFlow<Boolean> = _importing.asStateFlow()
    val exporting: StateFlow<Boolean> = _exporting.asStateFlow()

    val totalCount: StateFlow<Int> = _recordings
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val recordings: StateFlow<List<Recording>> = combine(_recordings, _query) { list, keyword ->
        RecordingQuery.filter(list, keyword)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun refresh() {
        viewModelScope.launch {
            reloadLibrary()
            _loaded.value = true
        }
    }

    /** Reloads the library; a failing repository keeps the previous list instead of crashing the scope. */
    private suspend fun reloadLibrary() {
        try {
            _recordings.value = repository.loadAll()
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Throwable) {
            // Keep the previous list so the screen stays usable.
        }
    }

    /** Finds a loaded recording by file name, bypassing the current search filter. */
    internal fun recordingByFileName(fileName: String): Recording? =
        _recordings.value.firstOrNull { it.fileName == fileName }

    /** Resolves a recording by file name, falling back to the repository when the list is not loaded yet. */
    internal suspend fun resolveRecording(fileName: String): Recording? {
        _recordings.value.firstOrNull { it.fileName == fileName }?.let { return it }
        return try {
            repository.loadAll().firstOrNull { it.fileName == fileName }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Throwable) {
            null
        }
    }

    fun setQuery(value: String) {
        _query.value = value
    }

    suspend fun rename(fileName: String, newTitle: String): RenameResult {
        val result = try {
            repository.rename(fileName, newTitle)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Throwable) {
            return RenameResult.Failed
        }
        if (result is RenameResult.Success) refresh()
        return result
    }

    suspend fun delete(fileName: String): Boolean {
        val deleted = try {
            repository.delete(fileName)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Throwable) {
            false
        }
        if (deleted) refresh()
        return deleted
    }

    /** Imports the picked document; [onResult] runs on the main thread with whether it succeeded. */
    fun importAudio(uri: Uri, onResult: (Boolean) -> Unit = {}) {
        val importer = importer
        if (importer == null) {
            onResult(false)
            return
        }
        importFrom({ importer.import(uri) }, onResult)
    }

    internal fun importFrom(source: suspend () -> Recording?, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            _importing.value = true
            var imported = false
            try {
                val recording = try {
                    source()
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (_: Throwable) {
                    null
                }
                imported = recording != null
                if (imported) {
                    reloadLibrary()
                    _loaded.value = true
                }
            } finally {
                _importing.value = false
            }
            onResult(imported)
        }
    }

    /** Saves a copy of [recording] to the document [uri] picked via the system save dialog. */
    fun exportAudio(uri: Uri, recording: Recording, onResult: (Boolean) -> Unit = {}) {
        val exporter = exporter
        if (exporter == null) {
            onResult(false)
            return
        }
        exportFrom({ if (exporter.exportTo(uri, recording)) 1 else 0 }) { count -> onResult(count > 0) }
    }

    /**
     * Same as [exportAudio] but resolves the recording by file name, so the pending export survives
     * configuration changes or process recreation while the system save dialog is open.
     */
    fun exportAudioByName(uri: Uri, fileName: String, onResult: (Boolean) -> Unit = {}) {
        val exporter = exporter
        if (exporter == null) {
            onResult(false)
            return
        }
        exportFrom({
            val target = resolveRecording(fileName)
            if (target != null && exporter.exportTo(uri, target)) 1 else 0
        }) { count -> onResult(count > 0) }
    }

    /** Exports every recording into the folder tree [treeUri]; [onResult] receives how many files were written. */
    fun exportAllTo(treeUri: Uri, onResult: (Int) -> Unit = {}) {
        val exporter = exporter
        if (exporter == null) {
            onResult(0)
            return
        }
        exportFrom({
            val items = _recordings.value.ifEmpty { repository.loadAll() }
            exporter.exportAllTo(treeUri, items)
        }, onResult)
    }

    internal fun exportFrom(source: suspend () -> Int, onResult: (Int) -> Unit = {}) {
        viewModelScope.launch {
            _exporting.value = true
            val count = try {
                try {
                    source().coerceAtLeast(0)
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (_: Throwable) {
                    0
                }
            } finally {
                _exporting.value = false
            }
            onResult(count)
        }
    }
}
