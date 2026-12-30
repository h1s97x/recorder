package com.zenkit.recorder.files

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zenkit.recorder.data.AudioPlayer
import com.zenkit.recorder.domain.recording.FavoriteStore
import com.zenkit.recorder.domain.recording.PendingRecording
import com.zenkit.recorder.domain.recording.PlaybackMath
import com.zenkit.recorder.domain.recording.Recording
import com.zenkit.recorder.domain.recording.RecordingQuery
import com.zenkit.recorder.domain.recording.RecordingRepository
import com.zenkit.recorder.domain.recording.RecordingSort
import com.zenkit.recorder.domain.recording.RecordingSortStore
import com.zenkit.recorder.domain.recording.RenameResult
import com.zenkit.recorder.domain.recording.TrashedRecording
import com.zenkit.recorder.domain.recording.Waveform
import com.zenkit.recorder.domain.recording.WaveformSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** In-list playback state: which recording is active, how far it has played and its waveform. */
data class InlinePlaybackState(
    val fileName: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val completed: Boolean = false,
    val loadFailed: Boolean = false,
    val waveform: List<Float> = emptyList(),
)

/** Multi-select state for batch actions in the recording list. */
data class LibrarySelectionState(
    val active: Boolean = false,
    val selected: Set<String> = emptySet(),
) {
    val count: Int get() = selected.size
}

/** Which subset of the library the list shows: everything or only starred recordings. */
enum class LibraryFilter {
    ALL,
    FAVORITES,
}

/**
 * Recording library: loading, search, rename, delete, importing, exporting and inline playback
 * (direct play/pause inside the file list without opening the player screen or another app).
 */
class RecordingsViewModel(
    private val repository: RecordingRepository,
    private val importer: AudioImporter? = null,
    private val exporter: RecordingExporter? = null,
    private val player: AudioPlayer? = null,
    private val waveformSource: WaveformSource? = null,
    private val sortStore: RecordingSortStore? = null,
    private val favoriteStore: FavoriteStore? = null,
) : ViewModel() {

    private val _recordings = MutableStateFlow<List<Recording>>(emptyList())
    private val _query = MutableStateFlow("")
    private val _sort = MutableStateFlow(
        runCatching { sortStore?.load() }.getOrNull() ?: RecordingSort.NEWEST,
    )
    private val _favorites = MutableStateFlow(
        runCatching { favoriteStore?.load() }.getOrNull()?.toSet() ?: emptySet(),
    )
    private val _filter = MutableStateFlow(LibraryFilter.ALL)
    private val _loaded = MutableStateFlow(false)
    private val _importing = MutableStateFlow(false)
    private val _exporting = MutableStateFlow(false)
    private val _inlinePlayback = MutableStateFlow(InlinePlaybackState())
    private val _pendingDrafts = MutableStateFlow<List<PendingRecording>>(emptyList())
    private val _selection = MutableStateFlow(LibrarySelectionState())
    private val _trash = MutableStateFlow<List<TrashedRecording>>(emptyList())

    val query: StateFlow<String> = _query.asStateFlow()
    val sort: StateFlow<RecordingSort> = _sort.asStateFlow()
    val favorites: StateFlow<Set<String>> = _favorites.asStateFlow()
    val filter: StateFlow<LibraryFilter> = _filter.asStateFlow()
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()
    val importing: StateFlow<Boolean> = _importing.asStateFlow()
    val exporting: StateFlow<Boolean> = _exporting.asStateFlow()
    val inlinePlayback: StateFlow<InlinePlaybackState> = _inlinePlayback.asStateFlow()
    val selection: StateFlow<LibrarySelectionState> = _selection.asStateFlow()
    val trash: StateFlow<List<TrashedRecording>> = _trash.asStateFlow()

    /** Unfinished `.part` drafts left by an interrupted recording, awaiting restore or cleanup. */
    val pendingDrafts: StateFlow<List<PendingRecording>> = _pendingDrafts.asStateFlow()

    val totalCount: StateFlow<Int> = _recordings
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    val recordings: StateFlow<List<Recording>> =
        combine(_recordings, _query, _sort, _favorites, _filter) { list, keyword, sort, favorites, filter ->
            visibleRecordings(list, keyword, sort, favorites, filter)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private fun visibleRecordings(
        list: List<Recording>,
        keyword: String,
        sort: RecordingSort,
        favorites: Set<String>,
        filter: LibraryFilter,
    ): List<Recording> {
        val sorted = RecordingQuery.filter(list, keyword, sort)
        return if (filter == LibraryFilter.FAVORITES) sorted.filter { it.fileName in favorites } else sorted
    }

    private var inlineTickerJob: Job? = null
    private var inlineWaveformJob: Job? = null

    init {
        player?.onCompletion = { onInlineCompleted() }
        player?.onFocusPaused = { onInlineFocusPaused() }
        player?.onFocusResumed = { onInlineFocusResumed() }
    }

    fun refresh() {
        viewModelScope.launch {
            reloadLibrary()
            reloadPendingDrafts()
            reloadTrash()
            _loaded.value = true
        }
    }

    /** Purges expired trash entries, then reloads the recycle bin; failures keep the previous list. */
    private suspend fun reloadTrash() {
        try {
            repository.purgeTrash(System.currentTimeMillis())
            _trash.value = repository.loadTrash()
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Throwable) {
            // The recycle bin is secondary to the library; keep its previous contents on failure.
        }
    }

    /** Reloads leftover `.part` drafts so the shell can prompt to restore or discard them. */
    private suspend fun reloadPendingDrafts() {
        try {
            _pendingDrafts.value = repository.pendingDrafts()
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Throwable) {
            // Keep the previous pending list; recovery is best-effort and must not break the library.
        }
    }

    /**
     * Promotes every pending draft into the library under a unique title. Drafts that fail stay in
     * [pendingDrafts] so the user can retry or discard them. Returns how many were restored.
     */
    suspend fun recoverPendingDrafts(): Int {
        val drafts = _pendingDrafts.value
        if (drafts.isEmpty()) return 0
        var recovered = 0
        for (draft in drafts) {
            val recording = try {
                repository.recoverDraft(draft)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Throwable) {
                null
            }
            if (recording != null) recovered++
        }
        reloadLibrary()
        reloadPendingDrafts()
        _loaded.value = true
        return recovered
    }

    /** Deletes every pending draft's temp file. Returns how many temp files were removed. */
    suspend fun discardPendingDrafts(): Int {
        val drafts = _pendingDrafts.value
        if (drafts.isEmpty()) return 0
        var discarded = 0
        for (draft in drafts) {
            val removed = try {
                repository.discardDraft(draft)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Throwable) {
                false
            }
            if (removed) discarded++
        }
        reloadPendingDrafts()
        return discarded
    }

    /** Reloads the library; a failing repository keeps the previous list instead of crashing the scope. */
    private suspend fun reloadLibrary() {
        try {
            _recordings.value = repository.loadAll()
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Throwable) {
            // Keep the previous list so the screen stays usable.
            return
        }
        val active = _inlinePlayback.value.fileName
        if (active != null && _recordings.value.none { it.fileName == active }) {
            stopInlinePlayback()
        }
        val existing = _recordings.value.mapTo(HashSet()) { it.fileName }
        val currentSelection = _selection.value
        if (currentSelection.active) {
            val kept = currentSelection.selected.filterTo(HashSet()) { it in existing }
            if (kept != currentSelection.selected) {
                _selection.update { it.copy(selected = kept) }
            }
        }
        val prunedFavorites = _favorites.value.filterTo(HashSet()) { it in existing }
        if (prunedFavorites != _favorites.value) {
            _favorites.value = prunedFavorites
            persistFavorites(prunedFavorites)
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

    /** Changes the list ordering and remembers it for the next launch. */
    fun setSort(sort: RecordingSort) {
        if (_sort.value == sort) return
        _sort.value = sort
        runCatching { sortStore?.save(sort) }
    }

    /** Switches the list between all recordings and starred-only. */
    fun setFilter(filter: LibraryFilter) {
        _filter.value = filter
    }

    /** Stars or unstars a recording; ignored for file names that are not in the library. */
    fun toggleFavorite(fileName: String) {
        if (recordingByFileName(fileName) == null) return
        val current = _favorites.value
        val updated = if (fileName in current) current - fileName else current + fileName
        _favorites.value = updated
        persistFavorites(updated)
    }

    private fun persistFavorites(favorites: Set<String>) {
        runCatching { favoriteStore?.save(favorites) }
    }

    private fun remapFavorite(oldFileName: String, newFileName: String) {
        val current = _favorites.value
        if (oldFileName !in current) return
        val updated = current - oldFileName + newFileName
        _favorites.value = updated
        persistFavorites(updated)
    }

    private fun removeFavorite(fileName: String) {
        val current = _favorites.value
        if (fileName !in current) return
        val updated = current - fileName
        _favorites.value = updated
        persistFavorites(updated)
    }

    suspend fun rename(fileName: String, newTitle: String): RenameResult {
        val result = try {
            repository.rename(fileName, newTitle)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Throwable) {
            return RenameResult.Failed
        }
        if (result is RenameResult.Success) {
            stopInlineIfActive(fileName)
            _selection.update { it.copy(selected = it.selected - fileName) }
            remapFavorite(fileName, result.recording.fileName)
            refresh()
        }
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
        if (deleted) {
            stopInlineIfActive(fileName)
            _selection.update { it.copy(selected = it.selected - fileName) }
            removeFavorite(fileName)
            refresh()
        }
        return deleted
    }

    /** Moves a trashed recording back into the library; returns true when it was restored. */
    suspend fun restoreFromTrash(fileName: String): Boolean {
        val restored = try {
            repository.restoreFromTrash(fileName)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Throwable) {
            false
        }
        if (restored) {
            reloadLibrary()
            reloadTrash()
            _loaded.value = true
        }
        return restored
    }

    /** Permanently deletes one entry from the recycle bin; returns true when it was removed. */
    suspend fun deleteFromTrash(fileName: String): Boolean {
        val removed = try {
            repository.deleteFromTrash(fileName)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Throwable) {
            false
        }
        if (removed) reloadTrash()
        return removed
    }

    /** Permanently deletes everything in the recycle bin; returns how many entries were removed. */
    suspend fun emptyTrash(): Int {
        val removed = try {
            repository.emptyTrash()
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Throwable) {
            0
        }
        if (removed > 0) reloadTrash()
        return removed
    }

    /** Enters multi-select mode, optionally pre-selecting [fileName] (long-press entry). */
    fun startSelection(fileName: String? = null) {
        stopInlinePlayback()
        val initial = fileName?.takeIf { recordingByFileName(it) != null }?.let { setOf(it) } ?: emptySet()
        _selection.value = LibrarySelectionState(active = true, selected = initial)
    }

    /** Toggles [fileName] inside an active selection; ignored when selection mode is off or stale. */
    fun toggleSelection(fileName: String) {
        if (!_selection.value.active) return
        if (recordingByFileName(fileName) == null) return
        _selection.update { state ->
            if (!state.active) {
                state
            } else {
                val updated = if (fileName in state.selected) state.selected - fileName else state.selected + fileName
                state.copy(selected = updated)
            }
        }
    }

    /** Selects every visible recording (respecting the search and filter); clears when all visible are selected. */
    fun toggleSelectAll() {
        val state = _selection.value
        if (!state.active) return
        val visible = visibleRecordings(
            _recordings.value,
            _query.value,
            _sort.value,
            _favorites.value,
            _filter.value,
        ).map { it.fileName }.toSet()
        val updated = if (visible.isNotEmpty() && state.selected.containsAll(visible)) {
            state.selected - visible
        } else {
            state.selected + visible
        }
        _selection.update { it.copy(selected = updated) }
    }

    /** Leaves multi-select mode and clears the selected set. */
    fun exitSelection() {
        if (_selection.value != LibrarySelectionState()) {
            _selection.value = LibrarySelectionState()
        }
    }

    /** Deletes every selected recording, then exits selection mode. Returns how many were removed. */
    suspend fun deleteSelected(): Int {
        val targets = _selection.value.selected.toList()
        if (targets.isEmpty()) {
            exitSelection()
            return 0
        }
        var deleted = 0
        for (fileName in targets) {
            val removed = try {
                repository.delete(fileName)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Throwable) {
                false
            }
            if (removed) {
                deleted++
                stopInlineIfActive(fileName)
                removeFavorite(fileName)
            }
        }
        reloadLibrary()
        reloadTrash()
        _loaded.value = true
        _selection.value = LibrarySelectionState()
        return deleted
    }

    /**
     * Starts, pauses or resumes playback of [recording] directly inside the list. Tapping the same
     * recording toggles play/pause (and restarts once finished); tapping another switches to it.
     */
    fun toggleInlinePlayback(recording: Recording) {
        val activePlayer = player ?: return
        val current = _inlinePlayback.value
        if (current.fileName == recording.fileName && !current.loadFailed) {
            if (current.isPlaying) {
                activePlayer.pause()
                _inlinePlayback.update { it.copy(isPlaying = false) }
                return
            }
            if (current.completed || (current.durationMs > 0L && current.positionMs >= current.durationMs)) {
                activePlayer.seekTo(0L)
                _inlinePlayback.update { it.copy(positionMs = 0L, completed = false) }
            }
            startInlinePlayback()
            return
        }
        startInlineSession(recording)
    }

    /** Stops inline playback and releases the player, e.g. when leaving the list or opening the player screen. */
    fun stopInlinePlayback() {
        inlineTickerJob?.cancel()
        inlineTickerJob = null
        inlineWaveformJob?.cancel()
        inlineWaveformJob = null
        if (_inlinePlayback.value.fileName != null) {
            runCatching { player?.release() }
            _inlinePlayback.value = InlinePlaybackState()
        }
    }

    /**
     * Moves the inline playback to [positionMs] without changing play/pause state (same contract as
     * the player screen's seek): a playing recording continues from the new spot, a paused or
     * completed one stays there until the play button is tapped.
     */
    fun seekInlinePlayback(positionMs: Long) {
        val activePlayer = player ?: return
        val current = _inlinePlayback.value
        if (current.fileName == null || current.loadFailed) return
        val target = PlaybackMath.clampPosition(positionMs, current.durationMs)
        runCatching { activePlayer.seekTo(target) }
        _inlinePlayback.update { it.copy(positionMs = target, completed = false) }
    }

    private fun stopInlineIfActive(fileName: String) {
        if (_inlinePlayback.value.fileName == fileName) stopInlinePlayback()
    }

    private fun startInlineSession(recording: Recording) {
        val activePlayer = player ?: return
        inlineTickerJob?.cancel()
        inlineTickerJob = null
        inlineWaveformJob?.cancel()
        inlineWaveformJob = null
        runCatching { activePlayer.release() }
        _inlinePlayback.value = InlinePlaybackState(
            fileName = recording.fileName,
            durationMs = recording.durationMs.coerceAtLeast(0L),
            waveform = Waveform.placeholder(recording.fileName),
        )
        try {
            activePlayer.load(recording.filePath)
        } catch (_: Throwable) {
            _inlinePlayback.update { it.copy(loadFailed = true) }
            return
        }
        val playerDuration = runCatching { activePlayer.durationMs() }.getOrDefault(0L)
        val duration = if (playerDuration > 0L) playerDuration else recording.durationMs.coerceAtLeast(0L)
        runCatching { activePlayer.setSpeed(1f) }
        _inlinePlayback.update { it.copy(durationMs = duration) }
        loadInlineWaveform(recording.fileName)
        startInlinePlayback()
        startInlineTicker()
    }

    private fun startInlinePlayback() {
        val activePlayer = player ?: return
        val started = try {
            activePlayer.play()
        } catch (_: Throwable) {
            false
        }
        if (!started) {
            _inlinePlayback.update { it.copy(isPlaying = false) }
            return
        }
        _inlinePlayback.update { it.copy(isPlaying = true, completed = false) }
    }

    private fun startInlineTicker() {
        inlineTickerJob?.cancel()
        inlineTickerJob = viewModelScope.launch {
            while (isActive) {
                delay(POLL_INTERVAL_MS)
                val current = _inlinePlayback.value
                val activePlayer = player
                if (activePlayer != null && current.fileName != null && current.isPlaying) {
                    val position = PlaybackMath.clampPosition(activePlayer.currentPositionMs(), current.durationMs)
                    _inlinePlayback.update { it.copy(positionMs = position) }
                }
            }
        }
    }

    /** Replaces the placeholder bars with the persisted recording-time waveform when one exists. */
    private fun loadInlineWaveform(fileName: String) {
        inlineWaveformJob?.cancel()
        inlineWaveformJob = null
        val source = waveformSource ?: return
        inlineWaveformJob = viewModelScope.launch {
            val levels = try {
                source.load(fileName)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Throwable) {
                null
            }
            val current = _inlinePlayback.value
            if (!levels.isNullOrEmpty() && current.fileName == fileName) {
                _inlinePlayback.update { it.copy(waveform = levels) }
            }
        }
    }

    private fun onInlineCompleted() {
        _inlinePlayback.update {
            if (it.fileName == null) it else it.copy(isPlaying = false, positionMs = it.durationMs, completed = true)
        }
    }

    private fun onInlineFocusPaused() {
        _inlinePlayback.update { if (it.isPlaying) it.copy(isPlaying = false) else it }
    }

    private fun onInlineFocusResumed() {
        _inlinePlayback.update {
            if (it.fileName != null && !it.loadFailed && !it.completed) it.copy(isPlaying = true) else it
        }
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

    override fun onCleared() {
        stopInlinePlayback()
        super.onCleared()
    }

    companion object {
        const val POLL_INTERVAL_MS = 100L
    }
}
