package com.zenkit.recorder.files

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zenkit.recorder.domain.recording.Recording
import com.zenkit.recorder.domain.recording.RecordingQuery
import com.zenkit.recorder.domain.recording.RecordingRepository
import com.zenkit.recorder.domain.recording.RenameResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Recording library: loading, search, rename and delete. */
class RecordingsViewModel(private val repository: RecordingRepository) : ViewModel() {

    private val _all = MutableStateFlow<List<Recording>>(emptyList())
    private val _query = MutableStateFlow("")
    private val _loaded = MutableStateFlow(false)

    val query: StateFlow<String> = _query.asStateFlow()
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    val totalCount: StateFlow<Int> = _all
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val recordings: StateFlow<List<Recording>> = combine(_all, _query) { list, keyword ->
        RecordingQuery.filter(list, keyword)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun refresh() {
        viewModelScope.launch {
            _all.value = repository.loadAll()
            _loaded.value = true
        }
    }

    fun setQuery(value: String) {
        _query.value = value
    }

    suspend fun rename(fileName: String, newTitle: String): RenameResult {
        val result = repository.rename(fileName, newTitle)
        if (result is RenameResult.Success) refresh()
        return result
    }

    suspend fun delete(fileName: String): Boolean {
        val deleted = repository.delete(fileName)
        if (deleted) refresh()
        return deleted
    }
}
